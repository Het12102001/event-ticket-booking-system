package com.eventbooking.backend.event;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record AddSeatsRequest(
        @NotNull @Positive @DecimalMax("2147483647") BigDecimal seats
) {
    @AssertTrue(message = "seats must be a whole number")
    public boolean isWholeQuantity() {
        return seats == null || seats.stripTrailingZeros().scale() <= 0;
    }
}
