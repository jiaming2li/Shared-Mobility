package com.mobility.vehicle.dto;

import com.mobility.vehicle.entity.Vehicle;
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
public class VehicleDto {
    private String id;

    @NotNull(message = "Vehicle type is required")
    private Vehicle.VehicleType type;

    @NotBlank(message = "Plate number is required")
    private String plateNumber;

    private String status;
    private Double batteryLevel;
    private Double lastLatitude;
    private Double lastLongitude;
    private Instant createdAt;
    private Instant updatedAt;

    public static VehicleDto fromEntity(Vehicle vehicle) {
        return VehicleDto.builder()
                .id(vehicle.getId())
                .type(vehicle.getType())
                .plateNumber(vehicle.getPlateNumber())
                .status(vehicle.getStatus())
                .batteryLevel(vehicle.getBatteryLevel())
                .lastLatitude(vehicle.getLastLatitude())
                .lastLongitude(vehicle.getLastLongitude())
                .createdAt(vehicle.getCreatedAt())
                .updatedAt(vehicle.getUpdatedAt())
                .build();
    }
}
