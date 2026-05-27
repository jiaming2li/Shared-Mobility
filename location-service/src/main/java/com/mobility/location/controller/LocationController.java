package com.mobility.location.controller;

import com.mobility.common.dto.ApiResponse;
import com.mobility.location.dto.LocationUpdateRequest;
import com.mobility.location.geohash.GeoHashIndexService;
import com.mobility.location.geohash.VehicleGeoEntry;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/locations")
public class LocationController {

    private final GeoHashIndexService geoHashIndexService;
    private final double defaultRadius;
    private final int defaultLimit;

    public LocationController(
            GeoHashIndexService geoHashIndexService,
            @Value("${location.query.default-radius-km:2.0}") double defaultRadius,
            @Value("${location.query.default-limit:10}") int defaultLimit) {
        this.geoHashIndexService = geoHashIndexService;
        this.defaultRadius = defaultRadius;
        this.defaultLimit = defaultLimit;
    }

    @PostMapping("/update")
    public ResponseEntity<ApiResponse<Void>> updateLocation(@Valid @RequestBody LocationUpdateRequest request) {
        geoHashIndexService.indexVehicle(
                request.getVehicleId(),
                request.getLatitude(),
                request.getLongitude(),
                request.getSpeed(),
                request.getHeading(),
                request.getBatteryLevel()
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.ok("Location updated", null));
    }

    @GetMapping("/vehicle/{vehicleId}")
    public ResponseEntity<ApiResponse<VehicleGeoEntry>> getVehicleLocation(@PathVariable String vehicleId) {
        return geoHashIndexService.getVehicleLocation(vehicleId)
                .map(entry -> ResponseEntity.ok(ApiResponse.ok(entry)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error("Vehicle location not found")));
    }

    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<List<VehicleGeoEntry>>> findNearby(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) Integer limit) {

        double radius = radiusKm != null ? radiusKm : defaultRadius;
        int lim = limit != null ? limit : defaultLimit;

        if (radius > 10.0) {
            radius = 10.0;
        }

        long start = System.nanoTime();
        List<VehicleGeoEntry> nearby = geoHashIndexService.findNearestVehicles(latitude, longitude, radius, lim);
        long elapsed = (System.nanoTime() - start) / 1_000_000;

        return ResponseEntity.ok(ApiResponse.<List<VehicleGeoEntry>>builder()
                .success(true)
                .message("Found " + nearby.size() + " vehicles in " + elapsed + "ms")
                .data(nearby)
                .timestamp(java.time.Instant.now())
                .build());
    }

    @DeleteMapping("/vehicle/{vehicleId}")
    public ResponseEntity<ApiResponse<Void>> removeVehicle(@PathVariable String vehicleId) {
        geoHashIndexService.removeVehicle(vehicleId);
        return ResponseEntity.ok(ApiResponse.ok("Vehicle removed from index", null));
    }
}
