package com.mobility.vehicle.grpc;

import com.mobility.grpc.VehicleGrpcServiceGrpc;
import com.mobility.grpc.*;
import com.mobility.vehicle.service.VehicleService;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

@GrpcService
public class VehicleGrpcServiceImpl extends VehicleGrpcServiceGrpc.VehicleGrpcServiceImplBase {

    private final VehicleService vehicleService;

    public VehicleGrpcServiceImpl(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @Override
    public void getVehicle(GetVehicleRequest request, StreamObserver<VehicleResponse> responseObserver) {
        try {
            var dto = vehicleService.getVehicle(request.getVehicleId());
            VehicleResponse response = VehicleResponse.newBuilder()
                    .setVehicleId(dto.getId())
                    .setType(dto.getType().name())
                    .setPlateNumber(dto.getPlateNumber())
                    .setStatus(dto.getStatus())
                    .setBatteryLevel(dto.getBatteryLevel() != null ? dto.getBatteryLevel() : 0.0)
                    .setLatitude(dto.getLastLatitude() != null ? dto.getLastLatitude() : 0.0)
                    .setLongitude(dto.getLastLongitude() != null ? dto.getLastLongitude() : 0.0)
                    .build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(io.grpc.Status.NOT_FOUND
                    .withDescription(e.getMessage())
                    .asRuntimeException());
        }
    }

    @Override
    public void updateVehicleStatus(UpdateStatusRequest request, StreamObserver<VehicleResponse> responseObserver) {
        var dto = vehicleService.updateVehicleStatus(request.getVehicleId(),
                com.mobility.vehicle.dto.UpdateStatusRequest.builder()
                        .status(request.getStatus())
                        .batteryLevel(request.getBatteryLevel())
                        .build());
        VehicleResponse response = VehicleResponse.newBuilder()
                .setVehicleId(dto.getId())
                .setType(dto.getType().name())
                .setPlateNumber(dto.getPlateNumber())
                .setStatus(dto.getStatus())
                .setBatteryLevel(dto.getBatteryLevel() != null ? dto.getBatteryLevel() : 0.0)
                .setLatitude(dto.getLastLatitude() != null ? dto.getLastLatitude() : 0.0)
                .setLongitude(dto.getLastLongitude() != null ? dto.getLastLongitude() : 0.0)
                .build();
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void listVehicles(ListVehiclesRequest request, StreamObserver<ListVehiclesResponse> responseObserver) {
        var vehicles = vehicleService.getAllVehicles(
                request.getStatus().isEmpty() ? null : request.getStatus(),
                request.getPage(),
                request.getSize()
        );
        ListVehiclesResponse.Builder builder = ListVehiclesResponse.newBuilder();
        for (var dto : vehicles) {
            builder.addVehicles(VehicleResponse.newBuilder()
                    .setVehicleId(dto.getId())
                    .setType(dto.getType().name())
                    .setPlateNumber(dto.getPlateNumber())
                    .setStatus(dto.getStatus())
                    .setBatteryLevel(dto.getBatteryLevel() != null ? dto.getBatteryLevel() : 0.0)
                    .build());
        }
        builder.setTotal(vehicles.size());
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }
}
