package com.showtime.payment_service.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Payment entity — one payment per booking.
 *
 * State machine:
 *  INITIATED → PROCESSING → SUCCESS
 *                        → FAILED
 *  SUCCESS   → REFUNDED
 *            → PARTIAL_REFUND
 *  INITIATED → EXPIRED (timeout)
 *  INITIATED → CANCELLED (user cancels)
 *
 * One payment can have multiple transactions
 * (initial debit + potential refund credits).
 */
@Entity
@Table(
    name = "payments",
    indexes = {
        @Index(name = "idx_payment_booking_id",
               columnList = "booking_id", unique = true),
        @Index(name = "idx_payment_user_id",
               columnList = "user_id"),
        @Index(name = "idx_payment_status",
               columnList = "status"),
        @Index(name = "idx_payment_gateway_ref",
               columnList = "gateway_payment_id")
    }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_id", nullable = false, unique = true)
    private Long bookingId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", length = 150)
    private String userEmail;

    @Column(name = "amount",
            nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "payment_method", length = 50)
    private String paymentMethod;       // UPI, CARD, NET_BANKING, WALLET

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "INITIATED";

    // ── Gateway fields ──
    @Column(name = "gateway_payment_id", length = 200)
    private String gatewayPaymentId;    // ID from payment gateway

    @Column(name = "gateway_order_id", length = 200)
    private String gatewayOrderId;      // Order ID sent to gateway

    @Column(name = "gateway_signature", length = 500)
    private String gatewaySignature;    // HMAC signature for verification

    @Column(name = "gateway_response", length = 1000)
    private String gatewayResponse;     // Raw gateway response (JSON)

    // ── Refund fields ──
    @Column(name = "refunded_amount",
            precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    @Column(name = "refund_reason", length = 500)
    private String refundReason;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    // ── Timestamps ──
    @Column(name = "initiated_at")
    private LocalDateTime initiatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ── Relationships ──
    @OneToMany(
        mappedBy     = "payment",
        cascade      = CascadeType.ALL,
        fetch        = FetchType.LAZY,
        orphanRemoval = true
    )
    @Builder.Default
    private List<Transaction> transactions = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt   = LocalDateTime.now();
        updatedAt   = LocalDateTime.now();
        initiatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // ── Helper ──
    public void addTransaction(Transaction transaction) {
        transactions.add(transaction);
        transaction.setPayment(this);
    }
}