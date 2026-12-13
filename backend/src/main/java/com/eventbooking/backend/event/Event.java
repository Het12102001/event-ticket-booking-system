package com.eventbooking.backend.event;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "events")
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
    private int seatsAvailable;

    Event(String eventCode, String name, String venue, String category, Instant dateTime,
          BigDecimal ticketPrice, int seatsAvailable) {
        this.eventCode = eventCode;
        this.name = name;
        this.venue = venue;
        this.category = category;
        this.dateTime = dateTime;
        this.ticketPrice = ticketPrice;
        this.seatsAvailable = seatsAvailable;
    }
}
