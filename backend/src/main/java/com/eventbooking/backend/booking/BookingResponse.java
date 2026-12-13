package com.eventbooking.backend.booking;

import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(
        Long id,
        Long eventId,
        String eventName,
        Instant eventDateTime,
        int tickets,
        BigDecimal totalPrice,
        Instant bookedAt,
        BookingStatus status
) {
    static BookingResponse from(Booking booking) {
        var event = booking.getEvent();
        return new BookingResponse(booking.getId(), event.getId(), event.getName(), event.getDateTime(),
                booking.getTickets(),
                booking.getTotalPrice(), booking.getBookedAt(), booking.getStatus());
    }
}
