package com.showtime.payment_service.repository;

import com.showtime.payment_service.entity.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for Payment entity.
 */
@Repository
public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    // ── Find by booking ──
    Optional<Payment> findByBookingId(Long bookingId);

    // ── Find by gateway ID ──
    Optional<Payment> findByGatewayPaymentId(String gatewayPaymentId);

    // ── Find by gateway order ID ──
    Optional<Payment> findByGatewayOrderId(String gatewayOrderId);

    // ── User payments ──
    Page<Payment> findByUserIdOrderByCreatedAtDesc(
            Long userId, Pageable pageable);

    // ── Payments by status ──
    List<Payment> findByStatus(String status);

    // ── Expired INITIATED payments ──
    @Query("SELECT p FROM Payment p " +
           "WHERE p.status = 'INITIATED' " +
           "AND p.expiresAt < :now")
    List<Payment> findExpiredInitiatedPayments(
            @Param("now") LocalDateTime now);

    // ── Admin: all payments paginated ──
    Page<Payment> findAllByOrderByCreatedAtDesc(Pageable pageable);

    // ── Duplicate payment check ──
    boolean existsByBookingIdAndStatusIn(
            Long bookingId, List<String> statuses);

    // ── Revenue stats ──
    @Query("SELECT SUM(p.amount) FROM Payment p " +
           "WHERE p.status = 'SUCCESS' " +
           "AND p.completedAt BETWEEN :from AND :to")
    Optional<java.math.BigDecimal> calculateRevenueBetween(
            @Param("from") LocalDateTime from,
            @Param("to")   LocalDateTime to);
}