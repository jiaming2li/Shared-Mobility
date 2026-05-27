package com.mobility.vehicle.service;

import com.mobility.vehicle.dto.UpdateStatusRequest;
import com.mobility.vehicle.dto.VehicleDto;
import com.mobility.vehicle.entity.Vehicle;
import com.mobility.vehicle.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VehicleServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    private VehicleService vehicleService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        vehicleService = new VehicleService(vehicleRepository, redisTemplate, "localhost", 9093);
    }

    @Test
    void registerVehicle_Success() {
        VehicleDto dto = VehicleDto.builder()
                .type(Vehicle.VehicleType.SCOOTER)
                .plateNumber("ABC-123")
                .batteryLevel(95.0)
                .build();

        Vehicle saved = Vehicle.builder()
                .id("test-id-123")
                .type(Vehicle.VehicleType.SCOOTER)
                .plateNumber("ABC-123")
                .status("AVAILABLE")
                .batteryLevel(95.0)
                .build();

        when(vehicleRepository.existsByPlateNumber("ABC-123")).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenReturn(saved);

        VehicleDto result = vehicleService.registerVehicle(dto);

        assertNotNull(result);
        assertEquals("test-id-123", result.getId());
        assertEquals(Vehicle.VehicleType.SCOOTER, result.getType());
        assertEquals("ABC-123", result.getPlateNumber());
        verify(vehicleRepository).save(any(Vehicle.class));
        verify(hashOperations, atLeastOnce()).put(anyString(), anyString(), anyString());
    }

    @Test
    void getVehicle_Success() {
        Vehicle vehicle = Vehicle.builder()
                .id("test-id")
                .type(Vehicle.VehicleType.CAR)
                .plateNumber("XYZ-999")
                .status("AVAILABLE")
                .batteryLevel(80.0)
                .build();

        when(vehicleRepository.findById("test-id")).thenReturn(Optional.of(vehicle));

        VehicleDto result = vehicleService.getVehicle("test-id");

        assertNotNull(result);
        assertEquals("test-id", result.getId());
        assertEquals(Vehicle.VehicleType.CAR, result.getType());
    }

    @Test
    void updateVehicleStatus_Success() {
        Vehicle vehicle = Vehicle.builder()
                .id("test-id")
                .type(Vehicle.VehicleType.BIKE)
                .plateNumber("BIKE-001")
                .status("AVAILABLE")
                .batteryLevel(50.0)
                .build();

        when(vehicleRepository.findById("test-id")).thenReturn(Optional.of(vehicle));
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateStatusRequest request = UpdateStatusRequest.builder()
                .status("IN_USE")
                .batteryLevel(45.0)
                .build();

        VehicleDto result = vehicleService.updateVehicleStatus("test-id", request);

        assertEquals("IN_USE", result.getStatus());
        assertEquals(45.0, result.getBatteryLevel());
    }
}
