package com.eventbooking.backend.exception;

public class DuplicateEventCodeException extends RuntimeException {

    public DuplicateEventCodeException(Throwable cause) {
        super("Event code already exists", cause);
    }
}
