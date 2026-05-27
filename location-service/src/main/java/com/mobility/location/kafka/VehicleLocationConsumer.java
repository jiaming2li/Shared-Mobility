package com.mobility.location.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mobility.common.constants.KafkaTopics;
import com.mobility.common.dto.LocationUpdateDto;
import com.mobility.location.geohash.GeoHashIndexService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class VehicleLocationConsumer {

    private static final Logger log = LoggerFactory.getLogger(VehicleLocationConsumer.class);

    private final GeoHashIndexService geoHashIndexService;
    private final ObjectMapper objectMapper;
    private final ExecutorService executor;

    public VehicleLocationConsumer(GeoHashIndexService geoHashIndexService, ObjectMapper objectMapper) {
        this.geoHashIndexService = geoHashIndexService;
        this.objectMapper = objectMapper;
        this.executor = Executors.newFixedThreadPool(
                Runtime.getRuntime().availableProcessors() * 2
        );
    }

    @KafkaListener(
            topics = KafkaTopics.VEHICLE_LOCATION_UPDATES,
            groupId = "location-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeLocationUpdates(List<String> messages, Acknowledgment ack) {
        long start = System.currentTimeMillis();
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for (String message : messages) {
            String msg = message;
            CompletableFuture.runAsync(() -> {
                try {
                    LocationUpdateDto dto = objectMapper.readValue(msg, LocationUpdateDto.class);
                    processLocationUpdate(dto);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    log.error("Failed to process location update: {}", msg, e);
                    failCount.incrementAndGet();
                    sendToDlq(msg, e.getMessage());
                }
            }, executor);
        }

        ack.acknowledge();
        long elapsed = System.currentTimeMillis() - start;
        if (elapsed > 50) {
            log.warn("Batch processing took {}ms (success={}, fail={})",
                    elapsed, successCount.get(), failCount.get());
        }
    }

    private void processLocationUpdate(LocationUpdateDto dto) {
        geoHashIndexService.indexVehicle(
                dto.getVehicleId(),
                dto.getLatitude(),
                dto.getLongitude(),
                dto.getSpeed(),
                dto.getHeading(),
                dto.getBatteryLevel()
        );
        log.debug("Indexed vehicle {} at ({}, {})",
                dto.getVehicleId(), dto.getLatitude(), dto.getLongitude());
    }

    private void sendToDlq(String message, String error) {
        log.warn("Sending to DLQ: {} (error: {})", message, error);
    }
}
