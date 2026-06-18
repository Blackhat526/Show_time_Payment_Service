package com.showtime.payment_service.controller;

import com.showtime.payment_service.constants.AppConstants;
import com.showtime.payment_service.dto.request.InitiatePaymentRequest;
import com.showtime.payment_service.dto.request.RefundRequest;
import com.showtime.payment_service.dto.request.VerifyPaymentRequest;
import com.showtime.payment_service.dto.response.ApiResponse;
import com.showtime.payment_service.dto.response.PaymentResponse;
import com.showtime.payment_service.dto.response.PaymentSummaryResponse;
import com.showtime.payment_service.service.PaymentService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Payment REST controller.
 *
 * All endpoints require JWT (via API Gateway headers):
 *   X-User-Id, X-User-Email, X-User-Roles
 *
 * Endpoints:
 *   POST /api/payments/initiate         — Step 1: Start payment
 *   POST /api/payments/verify           — Step 3: Verify payment
 *   POST /api/payments/{id}/refund      — Refund payment
 *   GET  /api/payments/{id}             — Get payment detail
 *   GET  /api/payments/booking/{id}     — Get by booking ID
 *   GET  /api/payments/user             — My payments
 *   GET  /api/payments/admin/all        — All payments (admin)
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentController.class);

    @Autowired
    private PaymentService paymentService;

    // ─────────────────────────────────────────────────────────
    // INITIATE
    // ─────────────────────────────────────────────────────────

    /**
     * POST /api/payments/initiate
     *
     * Step 1: Initiate payment for a booking.
     * Returns gatewayOrderId for frontend payment UI.
     *
     * Body: { bookingId, amount, paymentMethod }
     */
    @PostMapping("/initiate")
    public ResponseEntity<ApiResponse<PaymentResponse>> initiatePayment(
            @Valid @RequestBody InitiatePaymentRequest request,
            @RequestHeader(AppConstants.HEADER_USER_ID)    String userId,
            @RequestHeader(AppConstants.HEADER_USER_EMAIL) String userEmail) {

        log.info("Initiate payment: booking={}, user={}",
                request.getBookingId(), userId);

        PaymentResponse payment = paymentService.initiatePayment(
                request,
                Long.parseLong(userId),
                userEmail
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(payment,
                        "Payment initiated. Complete payment within 15 minutes."));
    }

    // ─────────────────────────────────────────────────────────
    // VERIFY
    // ─────────────────────────────────────────────────────────

    /**
     * POST /api/payments/verify
     *
     * Step 3: Verify payment after gateway callback.
     * On success: booking is confirmed, tickets generated.
     *
     * Body: { paymentId, gatewayPaymentId, gatewayOrderId, gatewaySignature }
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<PaymentResponse>> verifyPayment(
            @Valid @RequestBody VerifyPaymentRequest request,
            @RequestHeader(AppConstants.HEADER_USER_ID) String userId) {

        log.info("Verify payment: id={}, user={}",
                request.getPaymentId(), userId);

        PaymentResponse payment = paymentService.verifyPayment(
                request, Long.parseLong(userId));

        String message = payment.getStatus().equals(
                AppConstants.PAYMENT_STATUS_SUCCESS)
                ? "Payment successful! Your booking is confirmed."
                : "Payment failed: " + payment.getStatus()
                  + ". Please try again.";

        HttpStatus httpStatus = payment.getStatus().equals(
                AppConstants.PAYMENT_STATUS_SUCCESS)
                ? HttpStatus.OK
                : HttpStatus.PAYMENT_REQUIRED;

        return ResponseEntity.status(httpStatus)
                .body(ApiResponse.success(payment, message));
    }

    // ─────────────────────────────────────────────────────────
    // REFUND
    // ─────────────────────────────────────────────────────────

    /**
     * POST /api/payments/{id}/refund
     *
     * Process a full or partial refund.
     * Body: { amount (optional), reason }
     */
    @PostMapping("/{id}/refund")
    public ResponseEntity<ApiResponse<PaymentResponse>> refundPayment(
            @PathVariable Long id,
            @Valid @RequestBody RefundRequest request,
            @RequestHeader(AppConstants.HEADER_USER_ID)    String userId,
            @RequestHeader(value = AppConstants.HEADER_USER_ROLES,
                           defaultValue = "") String roles) {

        boolean isAdmin = roles.contains(AppConstants.ROLE_ADMIN);
        PaymentResponse payment = paymentService.processRefund(
                id, request, Long.parseLong(userId), isAdmin);

        return ResponseEntity.ok(ApiResponse.success(
                payment,
                "Refund of ₹" + (request.getAmount() != null
                        ? request.getAmount() : payment.getAmount())
                + " processed. Credit in 5-7 business days."));
    }

    // ─────────────────────────────────────────────────────────
    // READ
    // ─────────────────────────────────────────────────────────

    /**
     * GET /api/payments/{id}
     * Get payment detail by payment ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PaymentResponse>> getPaymentById(
            @PathVariable Long id,
            @RequestHeader(AppConstants.HEADER_USER_ID)    String userId,
            @RequestHeader(value = AppConstants.HEADER_USER_ROLES,
                           defaultValue = "") String roles) {

        boolean isAdmin = roles.contains(AppConstants.ROLE_ADMIN);
        PaymentResponse payment = paymentService.getPaymentById(
                id, Long.parseLong(userId), isAdmin);
        return ResponseEntity.ok(ApiResponse.success(payment));
    }

    /**
     * GET /api/payments/booking/{bookingId}
     * Get payment by booking ID.
     * Used on booking confirmation page.
     */
    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<ApiResponse<PaymentResponse>>
            getPaymentByBookingId(
                @PathVariable Long bookingId,
                @RequestHeader(AppConstants.HEADER_USER_ID)    String userId,
                @RequestHeader(value = AppConstants.HEADER_USER_ROLES,
                               defaultValue = "") String roles) {

        boolean isAdmin = roles.contains(AppConstants.ROLE_ADMIN);
        PaymentResponse payment = paymentService.getPaymentByBookingId(
                bookingId, Long.parseLong(userId), isAdmin);
        return ResponseEntity.ok(ApiResponse.success(payment));
    }

    /**
     * GET /api/payments/user
     * Get all payments for the logged-in user.
     */
    @GetMapping("/user")
    public ResponseEntity<ApiResponse<Page<PaymentSummaryResponse>>>
            getUserPayments(
                @RequestHeader(AppConstants.HEADER_USER_ID) String userId,
                @RequestParam(defaultValue = "0")  int page,
                @RequestParam(defaultValue = "10") int size) {

        Page<PaymentSummaryResponse> payments =
                paymentService.getUserPayments(
                        Long.parseLong(userId), page, size);

        return ResponseEntity.ok(
                ApiResponse.<Page<PaymentSummaryResponse>>builder()
                        .success(true).message("Payments fetched")
                        .data(payments)
                        .page(payments.getNumber())
                        .size(payments.getSize())
                        .totalElements(payments.getTotalElements())
                        .totalPages(payments.getTotalPages())
                        .build());
    }

    /**
     * GET /api/payments/admin/all
     * All payments — admin only.
     */
    @GetMapping("/admin/all")
    public ResponseEntity<ApiResponse<Page<PaymentSummaryResponse>>>
            getAllPayments(
                @RequestParam(defaultValue = "0")  int page,
                @RequestParam(defaultValue = "20") int size,
                @RequestHeader(value = AppConstants.HEADER_USER_ROLES,
                               defaultValue = "") String roles) {

        if (!roles.contains(AppConstants.ROLE_ADMIN)) {
            throw new com.showtime.payment_service.exception
                    .PaymentException("Admin role required.");
        }

        Page<PaymentSummaryResponse> payments =
                paymentService.getAllPayments(page, size);

        return ResponseEntity.ok(
                ApiResponse.<Page<PaymentSummaryResponse>>builder()
                        .success(true).message("All payments fetched")
                        .data(payments)
                        .page(payments.getNumber())
                        .size(payments.getSize())
                        .totalElements(payments.getTotalElements())
                        .totalPages(payments.getTotalPages())
                        .build());
    }
}