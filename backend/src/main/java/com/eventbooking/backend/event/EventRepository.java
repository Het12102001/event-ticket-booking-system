package com.eventbooking.backend.event;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByDateTimeAfterOrderByDateTimeAscIdAsc(Instant now);
}
