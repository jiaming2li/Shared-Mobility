package com.mobility.payment.service;

import com.mobility.common.constants.PaymentStatus;
import com.mobility.common.exception.BusinessException;
import com.mobility.common.exception.ResourceNotFoundException;
import com.mobility.payment.dto.PaymentDto;
import com.mobility.payment.dto.PaymentRequest;
import com.mobility.payment.entity.Payment;
import com.mobility.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public PaymentService(PaymentRepository paymentRepository,
                         RedisTemplate<String, String> redisTemplate,
                         KafkaTemplate<String, Object> kafkaTemplate) {
        this.paymentRepository = paymentRepository;
        this.redisTemplate = redisTemplate;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public PaymentDto processPayment(PaymentRequest request) {
        if (request.getIdempotencyKey() != null) {
            String cached = redisTemplate.opsForValue().get("payment:idempotency:" + request.getIdempotencyKey());
            if (cached != null) {
                log.info("Idempotent payment request detected: {}", request.getIdempotencyKey());
                return paymentRepository.findById(cached).map(PaymentDto::fromEntity)
                        .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            }
        }

        if (paymentRepository.existsByRideId(request.getRideId())) {
            throw new BusinessException("PAYMENT_EXISTS", "Payment already exists for this ride");
        }

        Payment payment = Payment.builder()
                .rideId(request.getRideId())
                .userId(request.getUserId())
                .amount(request.getAmount())
                .method(Payment.PaymentMethod.valueOf(request.getMethod()))
                .status(Payment.PaymentStatus.PROCESSING)
                .build();

        payment = paymentRepository.save(payment);

        boolean success = processWithPaymentGateway(payment);

        if (success) {
            payment.setStatus(Payment.PaymentStatus.COMPLETED);
            payment.setTransactionId(generateTransactionId());
        } else {
            payment.setStatus(Payment.PaymentStatus.FAILED);
            payment.setFailureReason("Payment gateway declined");
        }

        Payment saved = paymentRepository.save(payment);

        if (saved.getStatus() == Payment.PaymentStatus.COMPLETED && request.getIdempotencyKey() != null) {
            redisTemplate.opsForValue().set(
                    "payment:idempotency:" + request.getIdempotencyKey(),
                    saved.getId(),
                    24,
                    TimeUnit.HOURS
            );
        }

        publishPaymentEvent(saved, success ? "PAYMENT_COMPLETED" : "PAYMENT_FAILED");
        return PaymentDto.fromEntity(saved);
    }

    public PaymentDto getPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        return PaymentDto.fromEntity(payment);
    }

    public PaymentDto getPaymentByRide(String rideId) {
        Payment payment = paymentRepository.findByRideId(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for ride: " + rideId));
        return PaymentDto.fromEntity(payment);
    }

    @Transactional
    public PaymentDto refundPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        if (payment.getStatus() != Payment.PaymentStatus.COMPLETED) {
            throw new BusinessException("INVALID_STATUS", "Can only refund completed payments");
        }

        payment.setStatus(Payment.PaymentStatus.REFUNDED);
        Payment saved = paymentRepository.save(payment);
        publishPaymentEvent(saved, "PAYMENT_REFUNDED");
        return PaymentDto.fromEntity(saved);
    }

    private boolean processWithPaymentGateway(Payment payment) {
        log.info("Processing payment {} for amount {} via {}",
                payment.getId(), payment.getAmount(), payment.getMethod());
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return payment.getAmount().compareTo(BigDecimal.ZERO) > 0;
    }

    private String generateTransactionId() {
        return "TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    private void publishPaymentEvent(Payment payment, String eventType) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", eventType);
        event.put("paymentId", payment.getId());
        event.put("rideId", payment.getRideId());
        event.put("userId", payment.getUserId());
        event.put("amount", payment.getAmount());
        event.put("status", payment.getStatus().name());
        event.put("transactionId", payment.getTransactionId());
        event.put("timestamp", Instant.now().toString());
        kafkaTemplate.send("payment-events", payment.getId(), event);
    }
}
