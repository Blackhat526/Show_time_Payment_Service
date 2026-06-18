package com.showtime.payment_service.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transaction detail DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TransactionResponse {

    private Long          id;
    private String        type;
    private BigDecimal    amount;
    private String        currency;
    private String        status;
    private String        gatewayRef;
    private String        description;
    private String        failureReason;
    private LocalDateTime createdAt;
}