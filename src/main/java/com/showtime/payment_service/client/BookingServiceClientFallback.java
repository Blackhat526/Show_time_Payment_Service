package com.showtime.payment_service.client;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component
public class BookingServiceClientFallback implements BookingServiceClient {
    
    @Override
    public ResponseEntity<Map<String, Object>> confirmBooking(Long bookingId, Long paymentId) {
        // Return a fallback response when booking service is unavailable
        return ResponseEntity.status(503)
            .body(Map.of(
                "error", "Booking service unavailable",
                "bookingId", bookingId,
                "paymentId", paymentId
            ));
    }
}