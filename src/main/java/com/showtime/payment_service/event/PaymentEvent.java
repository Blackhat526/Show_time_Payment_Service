package com.showtime.payment_service.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Payment event published to RabbitMQ.
 *
 * Published when:
 *  - Payment succeeds  → payment.success routing key
 *  - Payment fails     → payment.failed  routing key
 *
 * Consumed by:
 *  - Booking Service  (confirm/expire booking)
 *  - Notification Service (send email/SMS)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private String     eventType;       // PAYMENT_SUCCESS, PAYMENT_FAILED
    private Long       paymentId;
    private Long       bookingId;
    private Long       userId;
    private String     userEmail;
    private BigDecimal amount;
    private String     currency;
    private String     paymentMethod;
    private String     gatewayPaymentId;
    private String     status;
    private String     failureReason;
    private String     timestamp;
}