package com.eventbooking.backend.booking;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record BookTicketsRequest(
        @NotNull @Positive @DecimalMax("2147483647") BigDecimal tickets
) {
    @AssertTrue(message = "tickets must be a whole number")
    public boolean isWholeQuantity() {
        return tickets == null || tickets.stripTrailingZeros().scale() <= 0;
    }
}
