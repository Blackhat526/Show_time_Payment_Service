package com.showtime.payment_service.repository;

import com.showtime.payment_service.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for Transaction entity.
 */
@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {

    // ── Transactions for a payment ──
    List<Transaction> findByPaymentIdOrderByCreatedAtAsc(Long paymentId);

    // ── Find by gateway ref ──
    List<Transaction> findByGatewayRef(String gatewayRef);

    // ── Count by type and status ──
    long countByPaymentIdAndType(Long paymentId, String type);
}