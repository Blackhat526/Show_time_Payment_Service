package com.showtime.payment_service.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request DTO for POST /api/payments/{id}/refund
 *
 * Supports both full and partial refunds.
 * amount = null → full refund
 * amount = X   → partial refund of X
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RefundRequest {

    // Optional: if null, full refund is processed
    @DecimalMin(value = "1.0",
                message = "Refund amount must be at least ₹1")
    private BigDecimal amount;

    @NotBlank(message = "Refund reason is required")
    private String reason;
}