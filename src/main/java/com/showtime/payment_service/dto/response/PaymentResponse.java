package com.showtime.payment_service.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Full payment detail response.
 * Includes all transactions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentResponse {

    private Long                    id;
    private Long                    bookingId;
    private Long                    userId;
    private String                  userEmail;
    private BigDecimal              amount;
    private String                  currency;
    private String                  paymentMethod;
    private String                  status;
    private String                  gatewayPaymentId;
    private String                  gatewayOrderId;
    private BigDecimal              refundedAmount;
    private String                  refundReason;
    private List<TransactionResponse> transactions;
    private LocalDateTime           initiatedAt;
    private LocalDateTime           completedAt;
    private LocalDateTime           refundedAt;
    private LocalDateTime           expiresAt;
    private LocalDateTime           createdAt;

    // Derived field
    private boolean canBeRefunded;
}