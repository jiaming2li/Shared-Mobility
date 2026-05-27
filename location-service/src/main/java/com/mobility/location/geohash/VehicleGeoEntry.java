package com.mobility.location.geohash;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleGeoEntry {
    private String vehicleId;
    private double latitude;
    private double longitude;
    private String geohash;
    private long timestamp;
    private Double speed;
    private Double heading;
    private Double batteryLevel;
    private Double distanceKm;
}
