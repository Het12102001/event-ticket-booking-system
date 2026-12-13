package com.eventbooking.backend.exception;

public class BookingAlreadyCancelledException extends RuntimeException {

    public BookingAlreadyCancelledException() {
        super("Booking is already cancelled");
    }
}
