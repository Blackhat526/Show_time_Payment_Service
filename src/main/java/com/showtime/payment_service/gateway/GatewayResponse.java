package com.showtime.payment_service.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standardized response from any payment gateway.
 * Both mock and real gateways return this object.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayResponse {

    private boolean success;
    private String  gatewayPaymentId;   // Unique ID from gateway
    private String  gatewayOrderId;     // Order ID
    private String  gatewaySignature;   // HMAC signature
    private String  rawResponse;        // Full JSON from gateway
    private String  failureReason;      // If success=false
    private String  errorCode;          // Gateway error code
}