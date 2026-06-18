package com.showtime.payment_service.service;

import com.showtime.payment_service.constants.AppConstants;
import com.showtime.payment_service.entity.Payment;
import com.showtime.payment_service.event.PaymentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Publishes payment events to RabbitMQ.
 *
 * Events:
 *  - payment.success → consumed by Booking + Notification Services
 *  - payment.failed  → consumed by Notification Service
 *
 * Dual confirmation pattern:
 *  1. Payment Service calls Booking Service via Feign (sync, fast)
 *  2. Payment Service publishes to RabbitMQ (async, reliable)
 *
 *  If Feign fails → RabbitMQ message ensures Booking Service
 *  still confirms the booking eventually.
 */
@Service
public class PaymentEventPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentEventPublisher.class);

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * Publish payment success event.
     */
    public void publishPaymentSuccess(Payment payment) {
        PaymentEvent event = buildEvent(payment, "PAYMENT_SUCCESS", null);
        publishEvent(event, AppConstants.PAYMENT_SUCCESS_ROUTING);
        log.info("Published PAYMENT_SUCCESS event for payment: {}",
                payment.getId());
    }

    /**
     * Publish payment failed event.
     */
    public void publishPaymentFailed(Payment payment,
                                      String failureReason) {
        PaymentEvent event = buildEvent(payment, "PAYMENT_FAILED",
                failureReason);
        publishEvent(event, AppConstants.PAYMENT_FAILED_ROUTING);
        log.info("Published PAYMENT_FAILED event for payment: {}",
                payment.getId());
    }

    // ─────────────────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────────────────

    private void publishEvent(PaymentEvent event, String routingKey) {
        try {
            rabbitTemplate.convertAndSend(
                    AppConstants.EXCHANGE_NAME,
                    routingKey,
                    event
            );
        } catch (Exception e) {
            log.error("Failed to publish payment event: {}. " +
                      "Payment status already updated in DB.",
                      e.getMessage());
        }
    }

    private PaymentEvent buildEvent(Payment payment,
                                     String eventType,
                                     String failureReason) {
        return PaymentEvent.builder()
                .eventType(eventType)
                .paymentId(payment.getId())
                .bookingId(payment.getBookingId())
                .userId(payment.getUserId())
                .userEmail(payment.getUserEmail())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .gatewayPaymentId(payment.getGatewayPaymentId())
                .status(payment.getStatus())
                .failureReason(failureReason)
                .timestamp(LocalDateTime.now().toString())
                .build();
    }
}