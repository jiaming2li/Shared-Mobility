package com.mobility.vehicle.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NearbyVehiclesResponse {
    private List<VehicleDto> vehicles;
    private double centerLatitude;
    private double centerLongitude;
    private double radiusKm;
}
