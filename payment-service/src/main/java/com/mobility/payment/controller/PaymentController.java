package com.mobility.payment.controller;

import com.mobility.common.dto.ApiResponse;
import com.mobility.payment.dto.PaymentDto;
import com.mobility.payment.dto.PaymentRequest;
import com.mobility.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/process")
    public ResponseEntity<ApiResponse<PaymentDto>> processPayment(@Valid @RequestBody PaymentRequest request) {
        PaymentDto payment = paymentService.processPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Payment processed successfully", payment));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PaymentDto>> getPayment(@PathVariable String id) {
        PaymentDto payment = paymentService.getPayment(id);
        return ResponseEntity.ok(ApiResponse.ok(payment));
    }

    @GetMapping("/ride/{rideId}")
    public ResponseEntity<ApiResponse<PaymentDto>> getPaymentByRide(@PathVariable String rideId) {
        PaymentDto payment = paymentService.getPaymentByRide(rideId);
        return ResponseEntity.ok(ApiResponse.ok(payment));
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<ApiResponse<PaymentDto>> refundPayment(@PathVariable String id) {
        PaymentDto payment = paymentService.refundPayment(id);
        return ResponseEntity.ok(ApiResponse.ok("Payment refunded", payment));
    }
}
