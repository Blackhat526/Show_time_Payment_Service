package com.showtime.payment_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * Feign client for Booking Service.
 *
 * Called by Payment Service to:
 *  - Confirm booking after successful payment
 *
 * Service discovery: lb://booking-service
 */
@FeignClient(
    name     = "booking-service",
    fallback = BookingServiceClientFallback.class
)
public interface BookingServiceClient {

    /**
     * Confirm a booking after payment success.
     * Calls PUT /api/bookings/{bookingId}/confirm
     */
    @PutMapping("/api/bookings/{bookingId}/confirm")
    ResponseEntity<Map<String, Object>> confirmBooking(
            @PathVariable("bookingId") Long bookingId,
            @RequestParam("paymentId") Long paymentId
    );
}