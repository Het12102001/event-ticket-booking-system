package com.eventbooking.backend.event;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateEventRequest(
        @NotBlank @Size(max = 255) String eventCode,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String venue,
        @NotBlank @Size(max = 255) String category,
        @NotNull Instant dateTime,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal ticketPrice,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0)
        @DecimalMax("2147483647") BigDecimal seatsAvailable
) {
}
