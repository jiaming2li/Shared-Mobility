package com.mobility.vehicle.controller;

import com.mobility.common.dto.ApiResponse;
import com.mobility.vehicle.dto.NearbyVehiclesResponse;
import com.mobility.vehicle.dto.UpdateStatusRequest;
import com.mobility.vehicle.dto.VehicleDto;
import com.mobility.vehicle.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<VehicleDto>> registerVehicle(@Valid @RequestBody VehicleDto dto) {
        VehicleDto created = vehicleService.registerVehicle(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Vehicle registered successfully", created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleDto>> getVehicle(@PathVariable String id) {
        VehicleDto vehicle = vehicleService.getVehicle(id);
        return ResponseEntity.ok(ApiResponse.ok(vehicle));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<VehicleDto>>> getAllVehicles(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        List<VehicleDto> vehicles = vehicleService.getAllVehicles(status, page, size);
        return ResponseEntity.ok(ApiResponse.ok(vehicles));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<VehicleDto>> updateStatus(
            @PathVariable String id,
            @RequestBody UpdateStatusRequest request) {
        VehicleDto updated = vehicleService.updateVehicleStatus(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Vehicle status updated", updated));
    }

    @PutMapping("/{id}/location")
    public ResponseEntity<ApiResponse<VehicleDto>> updateLocation(
            @PathVariable String id,
            @RequestParam Double latitude,
            @RequestParam Double longitude) {
        VehicleDto updated = vehicleService.updateLocation(id, latitude, longitude);
        return ResponseEntity.ok(ApiResponse.ok("Location updated", updated));
    }

    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<NearbyVehiclesResponse>> findNearby(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(defaultValue = "2.0") double radiusKm,
            @RequestParam(defaultValue = "10") int limit) {
        NearbyVehiclesResponse response = vehicleService.findNearbyVehicles(latitude, longitude, radiusKm, limit);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
