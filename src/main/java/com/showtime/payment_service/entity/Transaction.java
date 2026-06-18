package com.showtime.payment_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transaction entity — one record per payment attempt or refund.
 *
 * Types:
 *  DEBIT  = Money taken from user (booking payment)
 *  CREDIT = Money returned to user (refund)
 *
 * A payment typically has 1 transaction (debit).
 * Cancellation adds 1 more (credit/refund).
 */
@Entity
@Table(
    name = "transactions",
    indexes = {
        @Index(name = "idx_txn_payment_id",
               columnList = "payment_id"),
        @Index(name = "idx_txn_gateway_ref",
               columnList = "gateway_ref")
    }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "payment")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(name = "type", nullable = false, length = 20)
    private String type;           // DEBIT, CREDIT

    @Column(name = "amount",
            nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "status", nullable = false, length = 20)
    private String status;         // SUCCESS, FAILED, PENDING

    @Column(name = "gateway_ref", length = 200)
    private String gatewayRef;     // Gateway transaction reference

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}