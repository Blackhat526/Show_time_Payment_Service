package com.showtime.payment_service.constants;

/**
 * Application-wide constants for Payment Service.
 */
public final class AppConstants {

    private AppConstants() {}

    // ── Payment Status ──
    public static final String PAYMENT_STATUS_INITIATED  = "INITIATED";
    public static final String PAYMENT_STATUS_PROCESSING = "PROCESSING";
    public static final String PAYMENT_STATUS_SUCCESS    = "SUCCESS";
    public static final String PAYMENT_STATUS_FAILED     = "FAILED";
    public static final String PAYMENT_STATUS_REFUNDED   = "REFUNDED";
    public static final String PAYMENT_STATUS_PARTIAL_REFUND = "PARTIAL_REFUND";
    public static final String PAYMENT_STATUS_CANCELLED  = "CANCELLED";
    public static final String PAYMENT_STATUS_EXPIRED    = "EXPIRED";

    // ── Transaction Types ──
    public static final String TXN_TYPE_DEBIT  = "DEBIT";
    public static final String TXN_TYPE_CREDIT = "CREDIT";  // Refund

    // ── Transaction Status ──
    public static final String TXN_STATUS_SUCCESS = "SUCCESS";
    public static final String TXN_STATUS_FAILED  = "FAILED";
    public static final String TXN_STATUS_PENDING = "PENDING";

    // ── Payment Methods ──
    public static final String METHOD_UPI         = "UPI";
    public static final String METHOD_CARD        = "CARD";
    public static final String METHOD_NET_BANKING = "NET_BANKING";
    public static final String METHOD_WALLET      = "WALLET";

    // ── RabbitMQ ──
    public static final String EXCHANGE_NAME             = "showtime.exchange";
    public static final String PAYMENT_SUCCESS_ROUTING   = "payment.success";
    public static final String PAYMENT_FAILED_ROUTING    = "payment.failed";

    // ── Header Names (set by API Gateway) ──
    public static final String HEADER_USER_ID    = "X-User-Id";
    public static final String HEADER_USER_EMAIL = "X-User-Email";
    public static final String HEADER_USER_ROLES = "X-User-Roles";

    // ── Roles ──
    public static final String ROLE_ADMIN = "ROLE_ADMIN";
    public static final String ROLE_USER  = "ROLE_USER";

    // ── Currency ──
    public static final String CURRENCY_INR = "INR";
}