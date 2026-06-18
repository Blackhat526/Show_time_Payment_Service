package com.showtime.payment_service.service;

import com.showtime.payment_service.client.BookingServiceClient;
import com.showtime.payment_service.constants.AppConstants;
import com.showtime.payment_service.dto.request.InitiatePaymentRequest;
import com.showtime.payment_service.dto.request.RefundRequest;
import com.showtime.payment_service.dto.request.VerifyPaymentRequest;
import com.showtime.payment_service.dto.response.PaymentResponse;
import com.showtime.payment_service.dto.response.PaymentSummaryResponse;
import com.showtime.payment_service.dto.response.TransactionResponse;
import com.showtime.payment_service.entity.Payment;
import com.showtime.payment_service.entity.Transaction;
import com.showtime.payment_service.exception.PaymentException;
import com.showtime.payment_service.exception.ResourceNotFoundException;
import com.showtime.payment_service.gateway.GatewayResponse;
import com.showtime.payment_service.gateway.MockPaymentGateway;
import com.showtime.payment_service.repository.PaymentRepository;
import com.showtime.payment_service.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Core payment processing service.
 *
 * ═══════════════════════════════════════════════
 * PAYMENT FLOW
 * ═══════════════════════════════════════════════
 *
 * Step 1: POST /api/payments/initiate
 *   → Create payment record (INITIATED)
 *   → Call gateway.initiatePayment()
 *   → Return gatewayOrderId to frontend
 *
 * Step 2: Frontend shows payment UI
 *   → User enters UPI/card details
 *   → Gateway processes payment
 *   → Gateway returns gatewayPaymentId to frontend
 *
 * Step 3: POST /api/payments/verify
 *   → Frontend sends gatewayPaymentId + signature
 *   → Server calls gateway.verifyPayment()
 *   → If SUCCESS:
 *       → Update payment status → SUCCESS
 *       → Record transaction (DEBIT)
 *       → Call Booking Service to confirm booking
 *       → Publish payment.success event
 *   → If FAILED:
 *       → Update payment status → FAILED
 *       → Record transaction (DEBIT, FAILED)
 *       → Publish payment.failed event
 *
 * Step 4 (optional): POST /api/payments/{id}/refund
 *   → Validate payment is SUCCESS
 *   → Call gateway.processRefund()
 *   → Update payment status → REFUNDED
 *   → Record transaction (CREDIT)
 *   → Booking Service notified (booking → REFUNDED)
 */
@Service
public class PaymentService {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentService.class);

    @Autowired private PaymentRepository       paymentRepository;
    @Autowired private TransactionRepository   transactionRepository;
    @Autowired private MockPaymentGateway      paymentGateway;
    @Autowired private PaymentEventPublisher   eventPublisher;
    @Autowired private BookingServiceClient    bookingServiceClient;

    @Value("${payment.gateway.expiry-minutes:15}")
    private int paymentExpiryMinutes;

    // ─────────────────────────────────────────────────────────
    // STEP 1: INITIATE PAYMENT
    // ─────────────────────────────────────────────────────────

    /**
     * Initiate a payment for a booking.
     *
     * Creates payment record and gets gateway order ID.
     * Returns the order ID needed by frontend to show payment UI.
     */
    @Transactional
    public PaymentResponse initiatePayment(
            InitiatePaymentRequest request,
            Long userId,
            String userEmail) {

        log.info("Initiating payment: bookingId={}, amount={}, method={}",
                request.getBookingId(), request.getAmount(),
                request.getPaymentMethod());

        // ── Check for existing active payment ──
        if (paymentRepository.existsByBookingIdAndStatusIn(
                request.getBookingId(),
                List.of(AppConstants.PAYMENT_STATUS_INITIATED,
                        AppConstants.PAYMENT_STATUS_SUCCESS))) {
            throw new PaymentException(
                    "A payment already exists for booking: "
                    + request.getBookingId()
                    + ". Please check payment status.");
        }

        // ── Create payment record ──
        Payment payment = Payment.builder()
                .bookingId(request.getBookingId())
                .userId(userId)
                .userEmail(userEmail)
                .amount(request.getAmount())
                .currency(AppConstants.CURRENCY_INR)
                .paymentMethod(request.getPaymentMethod())
                .status(AppConstants.PAYMENT_STATUS_INITIATED)
                .expiresAt(LocalDateTime.now()
                        .plusMinutes(paymentExpiryMinutes))
                .build();

        Payment savedPayment = paymentRepository.save(payment);

        // ── Call gateway to create order ──
        GatewayResponse gatewayResponse =
                paymentGateway.initiatePayment(
                        request.getBookingId(),
                        userId,
                        request.getAmount(),
                        AppConstants.CURRENCY_INR,
                        request.getPaymentMethod()
                );

        if (!gatewayResponse.isSuccess()) {
            savedPayment.setStatus(AppConstants.PAYMENT_STATUS_FAILED);
            paymentRepository.save(savedPayment);
            throw new PaymentException(
                    "Payment initiation failed: "
                    + gatewayResponse.getFailureReason());
        }

        // ── Update with gateway order ID ──
        savedPayment.setGatewayOrderId(
                gatewayResponse.getGatewayOrderId());
        savedPayment.setGatewayResponse(
                gatewayResponse.getRawResponse());
        savedPayment = paymentRepository.save(savedPayment);

        log.info("Payment initiated: id={}, orderId={}",
                savedPayment.getId(),
                savedPayment.getGatewayOrderId());

        return mapToResponse(savedPayment);
    }

    // ─────────────────────────────────────────────────────────
    // STEP 3: VERIFY PAYMENT
    // ─────────────────────────────────────────────────────────

    /**
     * Verify payment after gateway callback.
     *
     * For mock gateway: calls verifyPayment() which simulates
     * success/failure based on configured success rate.
     *
     * For real gateway: verifies HMAC signature to prevent fraud.
     */
    @Transactional
    public PaymentResponse verifyPayment(VerifyPaymentRequest request,
                                          Long userId) {

        log.info("Verifying payment: id={}, gatewayPaymentId={}",
                request.getPaymentId(), request.getGatewayPaymentId());

        // ── Load payment ──
        Payment payment = paymentRepository
                .findById(request.getPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found: " + request.getPaymentId()));

        // ── Ownership check ──
        if (!payment.getUserId().equals(userId)) {
            throw new PaymentException(
                    "Unauthorized: Cannot verify this payment.");
        }

        // ── Validate status ──
        if (!AppConstants.PAYMENT_STATUS_INITIATED.equals(
                payment.getStatus())) {
            throw new PaymentException(
                    "Payment cannot be verified. Current status: "
                    + payment.getStatus());
        }

        // ── Check expiry ──
        if (LocalDateTime.now().isAfter(payment.getExpiresAt())) {
            payment.setStatus(AppConstants.PAYMENT_STATUS_EXPIRED);
            paymentRepository.save(payment);
            throw new PaymentException(
                    "Payment session has expired. Please initiate a new payment.");
        }

        // ── Update to PROCESSING ──
        payment.setStatus(AppConstants.PAYMENT_STATUS_PROCESSING);
        paymentRepository.save(payment);

        // ── Call gateway to verify ──
        GatewayResponse gatewayResponse = paymentGateway.verifyPayment(
                request.getGatewayPaymentId(),
                request.getGatewayOrderId(),
                request.getGatewaySignature()
        );

        if (gatewayResponse.isSuccess()) {
            return handlePaymentSuccess(payment, gatewayResponse);
        } else {
            return handlePaymentFailure(payment, gatewayResponse);
        }
    }

    // ─────────────────────────────────────────────────────────
    // REFUND
    // ─────────────────────────────────────────────────────────

    /**
     * Process a full or partial refund.
     *
     * Business rules:
     *  - Only SUCCESS payments can be refunded
     *  - Partial refund: amount < payment.amount
     *  - Full refund: amount = null or = payment.amount
     *  - Already refunded payments cannot be refunded again
     */
    @Transactional
    public PaymentResponse processRefund(Long paymentId,
                                          RefundRequest request,
                                          Long userId,
                                          boolean isAdmin) {

        log.info("Refund request: paymentId={}, userId={}",
                paymentId, userId);

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found: " + paymentId));

        // ── Ownership check ──
        if (!isAdmin && !payment.getUserId().equals(userId)) {
            throw new PaymentException(
                    "Unauthorized: Cannot refund this payment.");
        }

        // ── Validate refundable ──
        if (!AppConstants.PAYMENT_STATUS_SUCCESS.equals(
                payment.getStatus())) {
            throw new PaymentException(
                    "Only successful payments can be refunded. " +
                    "Current status: " + payment.getStatus());
        }

        if (AppConstants.PAYMENT_STATUS_REFUNDED.equals(
                payment.getStatus())) {
            throw new PaymentException(
                    "Payment has already been fully refunded.");
        }

        // ── Determine refund amount ──
        BigDecimal refundAmount = request.getAmount() != null
                ? request.getAmount()
                : payment.getAmount();    // Full refund

        // ── Validate refund amount ──
        BigDecimal alreadyRefunded = payment.getRefundedAmount() != null
                ? payment.getRefundedAmount()
                : BigDecimal.ZERO;

        BigDecimal remainingRefundable =
                payment.getAmount().subtract(alreadyRefunded);

        if (refundAmount.compareTo(remainingRefundable) > 0) {
            throw new PaymentException(
                    "Refund amount ₹" + refundAmount
                    + " exceeds remaining refundable amount ₹"
                    + remainingRefundable);
        }

        // ── Call gateway ──
        GatewayResponse gatewayResponse = paymentGateway.processRefund(
                payment.getGatewayPaymentId(),
                refundAmount,
                request.getReason()
        );

        if (!gatewayResponse.isSuccess()) {
            throw new PaymentException(
                    "Refund failed: " + gatewayResponse.getFailureReason());
        }

        // ── Update payment ──
        BigDecimal newRefundedTotal = alreadyRefunded.add(refundAmount);
        payment.setRefundedAmount(newRefundedTotal);
        payment.setRefundReason(request.getReason());
        payment.setRefundedAt(LocalDateTime.now());

        // Determine new status
        if (newRefundedTotal.compareTo(payment.getAmount()) >= 0) {
            payment.setStatus(AppConstants.PAYMENT_STATUS_REFUNDED);
        } else {
            payment.setStatus(
                    AppConstants.PAYMENT_STATUS_PARTIAL_REFUND);
        }

        // ── Record refund transaction ──
        Transaction refundTxn = Transaction.builder()
                .type(AppConstants.TXN_TYPE_CREDIT)
                .amount(refundAmount)
                .currency(AppConstants.CURRENCY_INR)
                .status(AppConstants.TXN_STATUS_SUCCESS)
                .gatewayRef(gatewayResponse.getGatewayPaymentId())
                .description("Refund: " + request.getReason())
                .build();

        payment.addTransaction(refundTxn);
        Payment saved = paymentRepository.save(payment);

        log.info("Refund processed: paymentId={}, amount={}",
                paymentId, refundAmount);

        return mapToResponse(saved);
    }

    // ─────────────────────────────────────────────────────────
    // READ
    // ─────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long paymentId,
                                           Long userId,
                                           boolean isAdmin) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found: " + paymentId));

        if (!isAdmin && !payment.getUserId().equals(userId)) {
            throw new PaymentException("Unauthorized.");
        }
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByBookingId(Long bookingId,
                                                   Long userId,
                                                   boolean isAdmin) {
        Payment payment = paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No payment found for booking: " + bookingId));

        if (!isAdmin && !payment.getUserId().equals(userId)) {
            throw new PaymentException("Unauthorized.");
        }
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public Page<PaymentSummaryResponse> getUserPayments(Long userId,
                                                          int page,
                                                          int size) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return paymentRepository
                .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::mapToSummary);
    }

    @Transactional(readOnly = true)
    public Page<PaymentSummaryResponse> getAllPayments(int page, int size) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return paymentRepository
                .findAllByOrderByCreatedAtDesc(pageable)
                .map(this::mapToSummary);
    }

    // ─────────────────────────────────────────────────────────
    // SCHEDULED: EXPIRE INITIATED PAYMENTS
    // ─────────────────────────────────────────────────────────

    /**
     * Runs every 10 minutes.
     * Marks INITIATED payments that have passed their expiry as EXPIRED.
     */
    @Scheduled(fixedDelay = 600000)
    @Transactional
    public void expireInitiatedPayments() {
        log.debug("Running payment expiry job...");

        List<Payment> expired = paymentRepository
                .findExpiredInitiatedPayments(LocalDateTime.now());

        if (expired.isEmpty()) return;

        log.info("Expiring {} initiated payments...", expired.size());

        for (Payment payment : expired) {
            payment.setStatus(AppConstants.PAYMENT_STATUS_EXPIRED);
            paymentRepository.save(payment);
            log.info("Payment expired: id={}, bookingId={}",
                    payment.getId(), payment.getBookingId());
        }
    }

    // ─────────────────────────────────────────────────────────
    // PRIVATE HANDLERS
    // ─────────────────────────────────────────────────────────

    @Transactional
    protected PaymentResponse handlePaymentSuccess(
            Payment payment,
            GatewayResponse gatewayResponse) {

        log.info("Payment SUCCESS: id={}, gatewayPaymentId={}",
                payment.getId(), gatewayResponse.getGatewayPaymentId());

        // ── Update payment ──
        payment.setStatus(AppConstants.PAYMENT_STATUS_SUCCESS);
        payment.setGatewayPaymentId(gatewayResponse.getGatewayPaymentId());
        payment.setGatewaySignature(gatewayResponse.getGatewaySignature());
        payment.setGatewayResponse(gatewayResponse.getRawResponse());
        payment.setCompletedAt(LocalDateTime.now());

        // ── Record debit transaction ──
        Transaction debitTxn = Transaction.builder()
                .type(AppConstants.TXN_TYPE_DEBIT)
                .amount(payment.getAmount())
                .currency(AppConstants.CURRENCY_INR)
                .status(AppConstants.TXN_STATUS_SUCCESS)
                .gatewayRef(gatewayResponse.getGatewayPaymentId())
                .description("Payment for booking ID: "
                        + payment.getBookingId())
                .build();

        payment.addTransaction(debitTxn);
        Payment saved = paymentRepository.save(payment);

        // ── Confirm booking via Feign (fast path) ──
        try {
            bookingServiceClient.confirmBooking(
                    payment.getBookingId(), saved.getId());
            log.info("Booking confirmed via Feign: bookingId={}",
                    payment.getBookingId());
        } catch (Exception e) {
            log.warn("Feign call to Booking Service failed: {}. " +
                     "RabbitMQ event will handle confirmation.",
                     e.getMessage());
        }

        // ── Publish payment success event (fallback + notification) ──
        eventPublisher.publishPaymentSuccess(saved);

        return mapToResponse(saved);
    }

    @Transactional
    protected PaymentResponse handlePaymentFailure(
            Payment payment,
            GatewayResponse gatewayResponse) {

        log.warn("Payment FAILED: id={}, reason={}",
                payment.getId(), gatewayResponse.getFailureReason());

        // ── Update payment ──
        payment.setStatus(AppConstants.PAYMENT_STATUS_FAILED);
        payment.setGatewayResponse(gatewayResponse.getRawResponse());
        payment.setCompletedAt(LocalDateTime.now());

        // ── Record failed transaction ──
        Transaction failedTxn = Transaction.builder()
                .type(AppConstants.TXN_TYPE_DEBIT)
                .amount(payment.getAmount())
                .currency(AppConstants.CURRENCY_INR)
                .status(AppConstants.TXN_STATUS_FAILED)
                .description("Failed payment attempt")
                .failureReason(gatewayResponse.getFailureReason())
                .build();

        payment.addTransaction(failedTxn);
        Payment saved = paymentRepository.save(payment);

        // ── Publish payment failed event ──
        eventPublisher.publishPaymentFailed(
                saved, gatewayResponse.getFailureReason());

        return mapToResponse(saved);
    }

    // ─────────────────────────────────────────────────────────
    // MAPPERS
    // ─────────────────────────────────────────────────────────

    public PaymentResponse mapToResponse(Payment payment) {
        List<TransactionResponse> transactions =
                payment.getTransactions() == null
                ? List.of()
                : payment.getTransactions().stream()
                        .map(t -> TransactionResponse.builder()
                                .id(t.getId())
                                .type(t.getType())
                                .amount(t.getAmount())
                                .currency(t.getCurrency())
                                .status(t.getStatus())
                                .gatewayRef(t.getGatewayRef())
                                .description(t.getDescription())
                                .failureReason(t.getFailureReason())
                                .createdAt(t.getCreatedAt())
                                .build())
                        .collect(Collectors.toList());

        boolean canRefund =
                AppConstants.PAYMENT_STATUS_SUCCESS
                        .equals(payment.getStatus())
                && !AppConstants.PAYMENT_STATUS_REFUNDED
                        .equals(payment.getStatus());

        return PaymentResponse.builder()
                .id(payment.getId())
                .bookingId(payment.getBookingId())
                .userId(payment.getUserId())
                .userEmail(payment.getUserEmail())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .status(payment.getStatus())
                .gatewayPaymentId(payment.getGatewayPaymentId())
                .gatewayOrderId(payment.getGatewayOrderId())
                .refundedAmount(payment.getRefundedAmount())
                .refundReason(payment.getRefundReason())
                .transactions(transactions)
                .initiatedAt(payment.getInitiatedAt())
                .completedAt(payment.getCompletedAt())
                .refundedAt(payment.getRefundedAt())
                .expiresAt(payment.getExpiresAt())
                .createdAt(payment.getCreatedAt())
                .canBeRefunded(canRefund)
                .build();
    }

    public PaymentSummaryResponse mapToSummary(Payment payment) {
        return PaymentSummaryResponse.builder()
                .id(payment.getId())
                .bookingId(payment.getBookingId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .status(payment.getStatus())
                .initiatedAt(payment.getInitiatedAt())
                .completedAt(payment.getCompletedAt())
                .build();
    }
}