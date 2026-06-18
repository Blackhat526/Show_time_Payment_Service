package com.showtime.payment_service.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lightweight payment summary for listing.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentSummaryResponse {

    private Long          id;
    private Long          bookingId;
    private BigDecimal    amount;
    private String        currency;
    private String        paymentMethod;
    private String        status;
    private LocalDateTime initiatedAt;
    private LocalDateTime completedAt;
}