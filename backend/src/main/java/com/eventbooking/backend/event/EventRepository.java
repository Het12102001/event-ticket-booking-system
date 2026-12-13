package com.eventbooking.backend.event;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {
    List<Event> findByDateTimeAfterOrderByDateTimeAscIdAsc(Instant now);

    @Modifying
    @Query("delete from Event event where event.id = :id")
    int deleteEventById(@Param("id") Long id);
}
