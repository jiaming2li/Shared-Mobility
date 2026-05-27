package com.mobility.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleLocationDto {
    private String vehicleId;
    private Double latitude;
    private Double longitude;
    private Double speed;
    private Double heading;
    private Double batteryLevel;
    private Instant timestamp;
    private Double distanceKm;
}
