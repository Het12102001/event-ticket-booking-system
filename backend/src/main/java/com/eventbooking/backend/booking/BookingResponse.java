package com.eventbooking.backend.booking;

import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(
        Long id,
        Long eventId,
        int tickets,
        BigDecimal totalPrice,
        Instant bookedAt,
        BookingStatus status
) {
    static BookingResponse from(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getEvent().getId(), booking.getTickets(),
                booking.getTotalPrice(), booking.getBookedAt(), booking.getStatus());
    }
}
