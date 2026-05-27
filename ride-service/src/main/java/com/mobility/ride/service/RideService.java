package com.mobility.ride.service;

import com.mobility.common.constants.RideStatus;
import com.mobility.common.constants.VehicleStatus;
import com.mobility.common.exception.BusinessException;
import com.mobility.common.exception.ResourceNotFoundException;
import com.mobility.common.util.HaversineDistance;
import com.mobility.ride.dto.RideDto;
import com.mobility.ride.dto.RideRequest;
import com.mobility.ride.entity.Ride;
import com.mobility.ride.repository.RideRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RideService {

    private static final Logger log = LoggerFactory.getLogger(RideService.class);
    private static final double BASE_FARE = 2.50;
    private static final double PER_KM_RATE = 1.20;
    private static final double PER_MINUTE_RATE = 0.30;

    private final RideRepository rideRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public RideService(RideRepository rideRepository, KafkaTemplate<String, Object> kafkaTemplate) {
        this.rideRepository = rideRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public RideDto requestRide(RideRequest request) {
        List<Ride> activeRides = rideRepository.findByUserIdAndStatusIn(
                request.getUserId(),
                List.of(RideStatus.REQUESTED, RideStatus.ACCEPTED, RideStatus.ACTIVE)
        );
        if (!activeRides.isEmpty()) {
            throw new BusinessException("ACTIVE_RIDE_EXISTS", "User already has an active ride");
        }

        Ride ride = Ride.builder()
                .userId(request.getUserId())
                .vehicleId(request.getVehicleId())
                .pickupLatitude(request.getPickupLatitude())
                .pickupLongitude(request.getPickupLongitude())
                .pickupAddress(request.getPickupAddress())
                .dropoffLatitude(request.getDropoffLatitude())
                .dropoffLongitude(request.getDropoffLongitude())
                .dropoffAddress(request.getDropoffAddress())
                .status(RideStatus.REQUESTED)
                .startedAt(Instant.now())
                .fareAmount(0.0)
                .distanceKm(0.0)
                .build();

        double estimatedFare = estimateFare(request);
        ride.setEstimatedFare(estimatedFare);

        Ride saved = rideRepository.save(ride);
        publishRideEvent(saved, "RIDE_REQUESTED");
        return RideDto.fromEntity(saved);
    }

    @Transactional
    public RideDto startRide(String rideId, String userId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (!ride.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED", "Not authorized to start this ride");
        }
        if (!ride.getStatus().equals(RideStatus.REQUESTED) && !ride.getStatus().equals(RideStatus.ACCEPTED)) {
            throw new BusinessException("INVALID_STATUS", "Cannot start ride with status: " + ride.getStatus());
        }

        ride.setStatus(RideStatus.ACTIVE);
        Ride saved = rideRepository.save(ride);
        publishRideEvent(saved, "RIDE_STARTED");
        return RideDto.fromEntity(saved);
    }

    @Transactional
    public RideDto completeRide(String rideId, String userId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (!ride.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED", "Not authorized to complete this ride");
        }
        if (!ride.getStatus().equals(RideStatus.ACTIVE)) {
            throw new BusinessException("INVALID_STATUS", "Cannot complete ride with status: " + ride.getStatus());
        }

        double distance = 0.0;
        if (ride.getPickupLatitude() != null && ride.getDropoffLatitude() != null) {
            distance = HaversineDistance.calculate(
                    ride.getPickupLatitude(), ride.getPickupLongitude(),
                    ride.getDropoffLatitude(), ride.getDropoffLongitude()
            );
        }
        ride.setDistanceKm(Math.round(distance * 100.0) / 100.0);
        ride.setEndedAt(Instant.now());

        long durationMinutes = (ride.getEndedAt().toEpochMilli() - ride.getStartedAt().toEpochMilli()) / 60000;
        double fare = calculateFare(distance, durationMinutes);
        ride.setFareAmount(Math.round(fare * 100.0) / 100.0);
        ride.setStatus(RideStatus.COMPLETED);

        Ride saved = rideRepository.save(ride);
        publishRideEvent(saved, "RIDE_COMPLETED");
        return RideDto.fromEntity(saved);
    }

    @Transactional
    public RideDto cancelRide(String rideId, String userId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (!ride.getUserId().equals(userId)) {
            throw new BusinessException("UNAUTHORIZED", "Not authorized to cancel this ride");
        }
        if (ride.getStatus().equals(RideStatus.COMPLETED) || ride.getStatus().equals(RideStatus.CANCELLED)) {
            throw new BusinessException("INVALID_STATUS", "Cannot cancel completed or already cancelled ride");
        }

        ride.setStatus(RideStatus.CANCELLED);
        if (ride.getEndedAt() == null) {
            ride.setEndedAt(Instant.now());
        }
        Ride saved = rideRepository.save(ride);
        publishRideEvent(saved, "RIDE_CANCELLED");
        return RideDto.fromEntity(saved);
    }

    public RideDto getRide(String rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));
        return RideDto.fromEntity(ride);
    }

    public List<RideDto> getUserRides(String userId, int page, int size) {
        return rideRepository.findByUserId(userId, PageRequest.of(page, size))
                .map(RideDto::fromEntity)
                .getContent();
    }

    private double estimateFare(RideRequest request) {
        double distance = 0.0;
        if (request.getPickupLatitude() != null && request.getDropoffLatitude() != null) {
            distance = HaversineDistance.calculate(
                    request.getPickupLatitude(), request.getPickupLongitude(),
                    request.getDropoffLatitude(), request.getDropoffLongitude()
            );
        }
        return BASE_FARE + (distance * PER_KM_RATE);
    }

    private double calculateFare(double distanceKm, long durationMinutes) {
        return BASE_FARE + (distanceKm * PER_KM_RATE) + (durationMinutes * PER_MINUTE_RATE);
    }

    private void publishRideEvent(Ride ride, String eventType) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", eventType);
        event.put("rideId", ride.getId());
        event.put("userId", ride.getUserId());
        event.put("vehicleId", ride.getVehicleId());
        event.put("status", ride.getStatus());
        event.put("fareAmount", ride.getFareAmount());
        event.put("distanceKm", ride.getDistanceKm());
        event.put("timestamp", Instant.now().toString());
        kafkaTemplate.send("ride-events", ride.getId(), event);
    }
}
