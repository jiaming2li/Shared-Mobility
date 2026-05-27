package com.mobility.ride.controller;

import com.mobility.common.dto.ApiResponse;
import com.mobility.ride.dto.RideDto;
import com.mobility.ride.dto.RideRequest;
import com.mobility.ride.service.RideService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/rides")
public class RideController {

    private final RideService rideService;

    public RideController(RideService rideService) {
        this.rideService = rideService;
    }

    @PostMapping("/request")
    public ResponseEntity<ApiResponse<RideDto>> requestRide(@Valid @RequestBody RideRequest request) {
        RideDto ride = rideService.requestRide(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Ride requested successfully", ride));
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<ApiResponse<RideDto>> startRide(
            @PathVariable String id,
            @RequestHeader("X-User-Id") String userId) {
        RideDto ride = rideService.startRide(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("Ride started", ride));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<RideDto>> completeRide(
            @PathVariable String id,
            @RequestHeader("X-User-Id") String userId) {
        RideDto ride = rideService.completeRide(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("Ride completed", ride));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<RideDto>> cancelRide(
            @PathVariable String id,
            @RequestHeader("X-User-Id") String userId) {
        RideDto ride = rideService.cancelRide(id, userId);
        return ResponseEntity.ok(ApiResponse.ok("Ride cancelled", ride));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RideDto>> getRide(@PathVariable String id) {
        RideDto ride = rideService.getRide(id);
        return ResponseEntity.ok(ApiResponse.ok(ride));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<RideDto>>> getUserRides(
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        List<RideDto> rides = rideService.getUserRides(userId, page, size);
        return ResponseEntity.ok(ApiResponse.ok(rides));
    }
}
