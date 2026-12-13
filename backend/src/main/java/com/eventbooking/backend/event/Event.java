package com.eventbooking.backend.event;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;
import java.time.Instant;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "events")
@DynamicUpdate
@Getter
@NoArgsConstructor(access = PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String eventCode;
    private String name;
    private String venue;
    private String category;
    private Instant dateTime;
    private BigDecimal ticketPrice;
    private long seatsAvailable;

    Event(String eventCode, String name, String venue, String category, Instant dateTime,
          BigDecimal ticketPrice, int seatsAvailable) {
        updateDetails(eventCode, name, venue, category, dateTime, ticketPrice);
        this.seatsAvailable = seatsAvailable;
    }

    void updateDetails(String eventCode, String name, String venue, String category,
                       Instant dateTime, BigDecimal ticketPrice) {
        this.eventCode = eventCode.strip();
        this.name = name.strip();
        this.venue = venue.strip();
        this.category = category.strip();
        this.dateTime = dateTime;
        this.ticketPrice = ticketPrice;
    }

    void reserveSeats(int quantity) {
        this.seatsAvailable -= quantity;
    }

    void addSeats(int quantity) {
        this.seatsAvailable = Math.addExact(this.seatsAvailable, quantity);
    }
}
