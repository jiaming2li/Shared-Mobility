package com.mobility.vehicle.repository;

import com.mobility.vehicle.entity.Vehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, String> {
    Optional<Vehicle> findByPlateNumber(String plateNumber);
    Page<Vehicle> findByStatus(String status, Pageable pageable);
    List<Vehicle> findByStatusIn(List<String> statuses);
    boolean existsByPlateNumber(String plateNumber);
}
