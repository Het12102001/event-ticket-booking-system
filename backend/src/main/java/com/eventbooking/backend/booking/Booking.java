package com.eventbooking.backend.booking;

import com.eventbooking.backend.event.Event;
import com.eventbooking.backend.user.entity.User;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "bookings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    private int tickets;
    private BigDecimal totalPrice;
    private Instant bookedAt;

    @Enumerated(EnumType.STRING)
    private BookingStatus status;

    Booking(User user, Event event, int tickets, Instant bookedAt) {
        this.user = user;
        this.event = event;
        this.tickets = tickets;
        this.totalPrice = event.getTicketPrice().multiply(BigDecimal.valueOf(tickets));
        this.bookedAt = bookedAt;
        this.status = BookingStatus.CONFIRMED;
    }

    void cancel() {
        this.status = BookingStatus.CANCELLED;
    }
}
