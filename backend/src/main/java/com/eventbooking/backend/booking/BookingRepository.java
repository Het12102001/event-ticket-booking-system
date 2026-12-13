package com.eventbooking.backend.booking;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface BookingRepository extends JpaRepository<Booking, Long> {
    @EntityGraph(attributePaths = "event")
    List<Booking> findByUserEmailOrderByBookedAtDescIdDesc(String email);
}
