package com.showtime.payment_service.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Random;
import java.util.UUID;

/**
 * Mock Payment Gateway — simulates a real payment gateway.
 *
 * ═══════════════════════════════════════════════
 * HOW IT WORKS
 * ═══════════════════════════════════════════════
 *
 * initiate:
 *  - Always succeeds
 *  - Returns a mock gatewayOrderId
 *  - Simulates the "create order" step of Razorpay/Stripe
 *
 * verify:
 *  - Simulates payment gateway callback verification
 *  - Uses configurable success rate (default: 90%)
 *  - Simulates processing delay
 *  - Returns mock gatewayPaymentId and signature
 *
 * refund:
 *  - Always succeeds in mock mode
 *  - Returns mock refund reference
 *
 * ═══════════════════════════════════════════════
 * REPLACING WITH REAL GATEWAY
 * ═══════════════════════════════════════════════
 *
 * To use Razorpay:
 *  1. Add razorpay-java SDK dependency
 *  2. Create RazorpayGateway implements PaymentGateway
 *  3. Set payment.gateway.provider=razorpay in yml
 *  4. Inject based on @ConditionalOnProperty
 */
@Component
public class MockPaymentGateway implements PaymentGateway {

    private static final Logger log =
            LoggerFactory.getLogger(MockPaymentGateway.class);

    @Value("${payment.gateway.mock.success-rate:0.9}")
    private double successRate;

    @Value("${payment.gateway.mock.processing-delay-ms:500}")
    private long processingDelayMs;

    private final Random random = new Random();

    // ─────────────────────────────────────────────────────────
    // INITIATE
    // ─────────────────────────────────────────────────────────

    @Override
    public GatewayResponse initiatePayment(Long bookingId,
                                            Long userId,
                                            BigDecimal amount,
                                            String currency,
                                            String method) {

        log.info("MockGateway: Initiating payment — booking={}, amount={} {}",
                bookingId, amount, currency);

        // Simulate order creation with the gateway
        String gatewayOrderId =
                "ORDER_" + bookingId + "_" + UUID.randomUUID()
                        .toString().substring(0, 8).toUpperCase();

        String rawResponse = String.format(
            "{\"id\":\"%s\",\"amount\":%s,\"currency\":\"%s\"," +
            "\"status\":\"created\",\"booking_id\":%d}",
            gatewayOrderId, amount.toString(), currency, bookingId
        );

        log.info("MockGateway: Order created — orderId={}", gatewayOrderId);

        return GatewayResponse.builder()
                .success(true)
                .gatewayOrderId(gatewayOrderId)
                .gatewayPaymentId(null)   // Not yet — assigned after payment
                .rawResponse(rawResponse)
                .build();
    }

    // ─────────────────────────────────────────────────────────
    // VERIFY
    // ─────────────────────────────────────────────────────────

    @Override
    public GatewayResponse verifyPayment(String gatewayPaymentId,
                                          String gatewayOrderId,
                                          String gatewaySignature) {

        log.info("MockGateway: Verifying payment — orderId={}",
                gatewayOrderId);

        // Simulate gateway processing delay
        simulateDelay();

        // Simulate success/failure based on configured rate
        boolean success = random.nextDouble() < successRate;

        if (success) {
            String paymentId = "PAY_" + UUID.randomUUID()
                    .toString().substring(0, 10).toUpperCase();
            String signature = "SIG_" + UUID.randomUUID()
                    .toString().replace("-", "").toUpperCase();

            String rawResponse = String.format(
                "{\"razorpay_payment_id\":\"%s\"," +
                "\"razorpay_order_id\":\"%s\"," +
                "\"razorpay_signature\":\"%s\"," +
                "\"status\":\"captured\"," +
                "\"timestamp\":\"%s\"}",
                paymentId, gatewayOrderId, signature,
                LocalDateTime.now().toString()
            );

            log.info("MockGateway: Payment SUCCESS — paymentId={}", paymentId);

            return GatewayResponse.builder()
                    .success(true)
                    .gatewayPaymentId(paymentId)
                    .gatewayOrderId(gatewayOrderId)
                    .gatewaySignature(signature)
                    .rawResponse(rawResponse)
                    .build();
        } else {
            // Simulate a random failure reason
            String[] reasons = {
                "Insufficient funds",
                "Card declined",
                "Bank server timeout",
                "Invalid CVV",
                "Transaction limit exceeded"
            };
            String reason = reasons[random.nextInt(reasons.length)];

            log.warn("MockGateway: Payment FAILED — reason={}", reason);

            return GatewayResponse.builder()
                    .success(false)
                    .gatewayOrderId(gatewayOrderId)
                    .failureReason(reason)
                    .errorCode("PAYMENT_DECLINED")
                    .rawResponse(
                        "{\"status\":\"failed\"," +
                        "\"error\":\"" + reason + "\"}"
                    )
                    .build();
        }
    }

    // ─────────────────────────────────────────────────────────
    // REFUND
    // ─────────────────────────────────────────────────────────

    @Override
    public GatewayResponse processRefund(String gatewayPaymentId,
                                          BigDecimal amount,
                                          String reason) {

        log.info("MockGateway: Processing refund — paymentId={}, amount={}",
                gatewayPaymentId, amount);

        simulateDelay();

        // Refunds always succeed in mock mode
        String refundId = "REFUND_" + UUID.randomUUID()
                .toString().substring(0, 8).toUpperCase();

        String rawResponse = String.format(
            "{\"id\":\"%s\",\"payment_id\":\"%s\"," +
            "\"amount\":%s,\"status\":\"processed\"," +
            "\"reason\":\"%s\",\"timestamp\":\"%s\"}",
            refundId, gatewayPaymentId,
            amount.toString(), reason,
            LocalDateTime.now().toString()
        );

        log.info("MockGateway: Refund SUCCESS — refundId={}", refundId);

        return GatewayResponse.builder()
                .success(true)
                .gatewayPaymentId(refundId)
                .rawResponse(rawResponse)
                .build();
    }

    // ─────────────────────────────────────────────────────────
    // HELPER
    // ─────────────────────────────────────────────────────────

    private void simulateDelay() {
        if (processingDelayMs > 0) {
            try {
                Thread.sleep(processingDelayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}