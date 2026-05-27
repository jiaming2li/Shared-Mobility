package com.mobility.vehicle.service;

import com.mobility.common.constants.VehicleStatus;
import com.mobility.common.dto.VehicleLocationDto;
import com.mobility.common.exception.BusinessException;
import com.mobility.common.exception.ResourceNotFoundException;
import com.mobility.vehicle.dto.NearbyVehiclesResponse;
import com.mobility.vehicle.dto.UpdateStatusRequest;
import com.mobility.vehicle.dto.VehicleDto;
import com.mobility.vehicle.entity.Vehicle;
import com.mobility.vehicle.repository.VehicleRepository;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class VehicleService {

    private static final Logger log = LoggerFactory.getLogger(VehicleService.class);

    private final VehicleRepository vehicleRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final String locationServiceHost;
    private final int locationServiceGrpcPort;

    public VehicleService(
            VehicleRepository vehicleRepository,
            RedisTemplate<String, String> redisTemplate,
            @Value("${location.service.host:localhost}") String locationServiceHost,
            @Value("${location.service.grpc.port:9093}") int locationServiceGrpcPort) {
        this.vehicleRepository = vehicleRepository;
        this.redisTemplate = redisTemplate;
        this.locationServiceHost = locationServiceHost;
        this.locationServiceGrpcPort = locationServiceGrpcPort;
    }

    @Transactional
    public VehicleDto registerVehicle(VehicleDto dto) {
        if (vehicleRepository.existsByPlateNumber(dto.getPlateNumber())) {
            throw new BusinessException("PLATE_EXISTS", "Vehicle with this plate number already exists");
        }

        Vehicle vehicle = Vehicle.builder()
                .type(dto.getType())
                .plateNumber(dto.getPlateNumber())
                .status(dto.getStatus() != null ? dto.getStatus() : VehicleStatus.AVAILABLE)
                .batteryLevel(dto.getBatteryLevel() != null ? dto.getBatteryLevel() : 100.0)
                .lastLatitude(dto.getLastLatitude())
                .lastLongitude(dto.getLastLongitude())
                .build();

        Vehicle saved = vehicleRepository.save(vehicle);
        cacheVehicleStatus(saved);
        return VehicleDto.fromEntity(saved);
    }

    public VehicleDto getVehicle(String id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + id));
        return VehicleDto.fromEntity(vehicle);
    }

    public List<VehicleDto> getAllVehicles(String status, int page, int size) {
        if (status != null && !status.isBlank()) {
            return vehicleRepository.findByStatus(status, org.springframework.data.domain.PageRequest.of(page, size))
                    .map(VehicleDto::fromEntity)
                    .getContent();
        }
        return vehicleRepository.findAll(org.springframework.data.domain.PageRequest.of(page, size))
                .map(VehicleDto::fromEntity)
                .getContent();
    }

    @Transactional
    public VehicleDto updateVehicleStatus(String id, UpdateStatusRequest request) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + id));

        if (request.getStatus() != null) {
            validateStatus(request.getStatus());
            vehicle.setStatus(request.getStatus());
        }
        if (request.getBatteryLevel() != null) {
            vehicle.setBatteryLevel(request.getBatteryLevel());
            if (request.getBatteryLevel() < 20) {
                vehicle.setStatus(VehicleStatus.LOW_BATTERY);
            }
        }

        Vehicle saved = vehicleRepository.save(vehicle);
        cacheVehicleStatus(saved);
        return VehicleDto.fromEntity(saved);
    }

    @Transactional
    public VehicleDto updateLocation(String id, Double latitude, Double longitude) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + id));
        vehicle.setLastLatitude(latitude);
        vehicle.setLastLongitude(longitude);
        return VehicleDto.fromEntity(vehicleRepository.save(vehicle));
    }

    public NearbyVehiclesResponse findNearbyVehicles(double latitude, double longitude, double radiusKm, int limit) {
        try {
            ManagedChannel channel = ManagedChannelBuilder
                    .forAddress(locationServiceHost, locationServiceGrpcPort)
                    .usePlaintext()
                    .build();

            com.mobility.grpc.LocationServiceGrpc.LocationServiceBlockingStub stub =
                    com.mobility.grpc.LocationServiceGrpc.newBlockingStub(channel);

            com.mobility.grpc.NearbyRequest request = com.mobility.grpc.NearbyRequest.newBuilder()
                    .setLatitude(latitude)
                    .setLongitude(longitude)
                    .setRadiusKm(radiusKm)
                    .setLimit(limit)
                    .build();

            com.mobility.grpc.NearbyResponse response = stub.getNearbyVehicles(request);
            channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);

            List<VehicleDto> vehicles = response.getVehiclesList().stream()
                    .map(v -> VehicleDto.builder()
                            .id(v.getVehicleId())
                            .lastLatitude(v.getLatitude())
                            .lastLongitude(v.getLongitude())
                            .batteryLevel(v.getBatteryLevel())
                            .status(v.getStatus())
                            .build())
                    .collect(Collectors.toList());

            return NearbyVehiclesResponse.builder()
                    .vehicles(vehicles)
                    .centerLatitude(latitude)
                    .centerLongitude(longitude)
                    .radiusKm(radiusKm)
                    .build();
        } catch (Exception e) {
            log.warn("gRPC call to location service failed, falling back: {}", e.getMessage());
            return NearbyVehiclesResponse.builder()
                    .vehicles(List.of())
                    .centerLatitude(latitude)
                    .centerLongitude(longitude)
                    .radiusKm(radiusKm)
                    .build();
        }
    }

    private void cacheVehicleStatus(Vehicle vehicle) {
        redisTemplate.opsForHash().put("vehicle:status:" + vehicle.getId(), "status", vehicle.getStatus());
        redisTemplate.opsForHash().put("vehicle:status:" + vehicle.getId(), "battery", String.valueOf(vehicle.getBatteryLevel()));
        redisTemplate.expire("vehicle:status:" + vehicle.getId(), 1, TimeUnit.HOURS);
    }

    private void validateStatus(String status) {
        List<String> validStatuses = List.of(
                VehicleStatus.AVAILABLE, VehicleStatus.IN_USE,
                VehicleStatus.MAINTENANCE, VehicleStatus.LOW_BATTERY, VehicleStatus.OFFLINE
        );
        if (!validStatuses.contains(status)) {
            throw new BusinessException("INVALID_STATUS", "Invalid vehicle status: " + status);
        }
    }
}
