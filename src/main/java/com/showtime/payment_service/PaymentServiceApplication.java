package com.showtime.payment_service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * ShowTime Payment Service
 *
 * Handles:
 *  - Payment initiation
 *  - Mock payment gateway integration
 *  - Payment verification
 *  - Refund processing
 *  - Transaction records
 *  - RabbitMQ event publishing (payment.success, payment.failed)
 *  - Booking confirmation via Feign call
 *
 * Database: PostgreSQL (showtime_payment)
 * Events:   RabbitMQ
 * Port:     8085
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class PaymentServiceApplication {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentServiceApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
        log.info("╔══════════════════════════════════════════════╗");
        log.info("║     ShowTime - Payment Service Started       ║");
        log.info("║     Port     : 8085                          ║");
        log.info("║     Database : PostgreSQL (showtime_payment) ║");
        log.info("║     Gateway  : Mock (dev mode)               ║");
        log.info("╚══════════════════════════════════════════════╝");
    }
}