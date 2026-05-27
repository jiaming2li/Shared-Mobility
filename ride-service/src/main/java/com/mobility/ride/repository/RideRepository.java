package com.mobility.ride.repository;

import com.mobility.ride.entity.Ride;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RideRepository extends JpaRepository<Ride, String> {
    Page<Ride> findByUserId(String userId, Pageable pageable);
    Page<Ride> findByVehicleId(String vehicleId, Pageable pageable);
    Page<Ride> findByStatus(String status, Pageable pageable);
    List<Ride> findByUserIdAndStatusIn(String userId, List<String> statuses);

    @Query("SELECT r FROM Ride r WHERE r.userId = :userId AND r.status = :status")
    Page<Ride> findActiveRide(@Param("userId") String userId, @Param("status") String status, Pageable pageable);
}
