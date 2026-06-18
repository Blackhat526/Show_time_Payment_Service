package com.showtime.payment_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request DTO for POST /api/payments/initiate
 *
 * Called after booking is created (PENDING status).
 * Initiates payment with the gateway.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InitiatePaymentRequest {

    @NotNull(message = "Booking ID is required")
    private Long bookingId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "1.0", message = "Amount must be at least ₹1")
    private BigDecimal amount;

    @NotBlank(message = "Payment method is required")
    private String paymentMethod;     // UPI, CARD, NET_BANKING, WALLET

    // Optional — UPI VPA or card details (in production: tokenized)
    private String upiId;             // e.g., "user@paytm"
    private String cardLast4;         // Last 4 digits (display only)
}