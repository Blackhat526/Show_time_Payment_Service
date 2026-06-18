package com.showtime.payment_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for POST /api/payments/verify
 *
 * Sent after frontend receives gateway callback.
 * Contains gateway IDs for server-side verification.
 *
 * For real gateways (Razorpay):
 *  gatewayPaymentId = razorpay_payment_id
 *  gatewayOrderId   = razorpay_order_id
 *  gatewaySignature = razorpay_signature (HMAC-SHA256)
 *
 * For mock: just pass the values from initiate response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VerifyPaymentRequest {

    @NotNull(message = "Payment ID is required")
    private Long paymentId;

    @NotBlank(message = "Gateway payment ID is required")
    private String gatewayPaymentId;

    @NotBlank(message = "Gateway order ID is required")
    private String gatewayOrderId;

    // Optional for mock — required for real gateways
    private String gatewaySignature;
}