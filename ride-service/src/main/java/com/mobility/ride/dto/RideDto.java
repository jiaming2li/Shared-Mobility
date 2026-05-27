package com.mobility.ride.dto;

import com.mobility.ride.entity.Ride;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RideDto {
    private String id;
    private String userId;
    private String vehicleId;

    private Double pickupLatitude;
    private Double pickupLongitude;
    private String pickupAddress;

    private Double dropoffLatitude;
    private Double dropoffLongitude;
    private String dropoffAddress;

    private String status;
    private Instant startedAt;
    private Instant endedAt;
    private Double distanceKm;
    private Double fareAmount;
    private Instant createdAt;
    private Instant updatedAt;

    public static RideDto fromEntity(Ride ride) {
        return RideDto.builder()
                .id(ride.getId())
                .userId(ride.getUserId())
                .vehicleId(ride.getVehicleId())
                .pickupLatitude(ride.getPickupLatitude())
                .pickupLongitude(ride.getPickupLongitude())
                .pickupAddress(ride.getPickupAddress())
                .dropoffLatitude(ride.getDropoffLatitude())
                .dropoffLongitude(ride.getDropoffLongitude())
                .dropoffAddress(ride.getDropoffAddress())
                .status(ride.getStatus())
                .startedAt(ride.getStartedAt())
                .endedAt(ride.getEndedAt())
                .distanceKm(ride.getDistanceKm())
                .fareAmount(ride.getFareAmount())
                .createdAt(ride.getCreatedAt())
                .updatedAt(ride.getUpdatedAt())
                .build();
    }
}
