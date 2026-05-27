package com.mobility.location.grpc;

import com.mobility.location.geohash.GeoHashIndexService;
import com.mobility.location.geohash.VehicleGeoEntry;
import com.mobility.grpc.LocationServiceGrpc;
import com.mobility.grpc.*;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.List;
import java.util.Optional;

@GrpcService
public class LocationGrpcServiceImpl extends LocationServiceGrpc.LocationServiceImplBase {

    private final GeoHashIndexService geoHashIndexService;

    public LocationGrpcServiceImpl(GeoHashIndexService geoHashIndexService) {
        this.geoHashIndexService = geoHashIndexService;
    }

    @Override
    public void getVehicleLocation(GetLocationRequest request, StreamObserver<LocationResponse> responseObserver) {
        Optional<VehicleGeoEntry> entry = geoHashIndexService.getVehicleLocation(request.getVehicleId());
        if (entry.isPresent()) {
            VehicleGeoEntry e = entry.get();
            LocationResponse response = LocationResponse.newBuilder()
                    .setVehicleId(e.getVehicleId())
                    .setLatitude(e.getLatitude())
                    .setLongitude(e.getLongitude())
                    .setSpeed(e.getSpeed() != null ? e.getSpeed() : 0.0)
                    .setHeading(e.getHeading() != null ? e.getHeading() : 0.0)
                    .setBatteryLevel(e.getBatteryLevel() != null ? e.getBatteryLevel() : 0.0)
                    .setTimestamp(e.getTimestamp())
                    .setGeohash(e.getGeohash() != null ? e.getGeohash() : "")
                    .build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } else {
            responseObserver.onError(io.grpc.Status.NOT_FOUND
                    .withDescription("Vehicle location not found: " + request.getVehicleId())
                    .asRuntimeException());
        }
    }

    @Override
    public void getNearbyVehicles(NearbyRequest request, StreamObserver<NearbyResponse> responseObserver) {
        List<VehicleGeoEntry> nearby = geoHashIndexService.findNearestVehicles(
                request.getLatitude(),
                request.getLongitude(),
                request.getRadiusKm(),
                request.getLimit()
        );

        NearbyResponse.Builder builder = NearbyResponse.newBuilder();
        for (VehicleGeoEntry e : nearby) {
            builder.addVehicles(NearbyVehicle.newBuilder()
                    .setVehicleId(e.getVehicleId())
                    .setLatitude(e.getLatitude())
                    .setLongitude(e.getLongitude())
                    .setDistanceKm(e.getDistanceKm() != null ? e.getDistanceKm() : 0.0)
                    .setBatteryLevel(e.getBatteryLevel() != null ? e.getBatteryLevel() : 0.0)
                    .setStatus("AVAILABLE")
                    .build());
        }

        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }

    @Override
    public void streamLocationUpdates(StreamRequest request, StreamObserver<LocationResponse> responseObserver) {
        responseObserver.onCompleted();
    }
}
