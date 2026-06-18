package com.showtime.payment_service.gateway;

import java.math.BigDecimal;

/**
 * Payment gateway interface.
 *
 * Abstracts the payment gateway implementation.
 * Currently: MockPaymentGateway
 * Future:    RazorpayGateway, StripeGateway
 *
 * To switch gateway: change payment.gateway.provider
 * in application.yml and implement this interface.
 */
public interface PaymentGateway {

    /**
     * Initiate a payment with the gateway.
     * Returns a gateway order/session that the frontend uses
     * to show the payment UI (for real gateways).
     *
     * @param bookingId  our booking ID
     * @param userId     paying user's ID
     * @param amount     amount in INR
     * @param currency   "INR"
     * @param method     UPI/CARD/NET_BANKING/WALLET
     * @return GatewayResponse with gatewayOrderId
     */
    GatewayResponse initiatePayment(Long bookingId,
                                    Long userId,
                                    BigDecimal amount,
                                    String currency,
                                    String method);

    /**
     * Verify a payment after the gateway callback.
     * For real gateways: verify HMAC signature.
     * For mock: simulate success/failure.
     *
     * @param gatewayPaymentId  ID returned by gateway
     * @param gatewayOrderId    Order ID we sent
     * @param gatewaySignature  HMAC signature to verify
     * @return GatewayResponse with success/failure
     */
    GatewayResponse verifyPayment(String gatewayPaymentId,
                                   String gatewayOrderId,
                                   String gatewaySignature);

    /**
     * Process a refund.
     *
     * @param gatewayPaymentId  original payment ID
     * @param amount            refund amount
     * @param reason            refund reason
     * @return GatewayResponse
     */
    GatewayResponse processRefund(String gatewayPaymentId,
                                   BigDecimal amount,
                                   String reason);
}