package com.eventbooking.backend.exception;

public class EventConflictException extends RuntimeException {

    public EventConflictException(String message) {
        super(message);
    }

    public EventConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
