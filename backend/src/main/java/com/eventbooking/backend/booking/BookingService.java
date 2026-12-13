package com.eventbooking.backend.booking;

import com.eventbooking.backend.event.EventService;
import com.eventbooking.backend.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final EventService eventService;
    private final UserRepository userRepository;

    BookingService(BookingRepository bookingRepository, EventService eventService,
                   UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.eventService = eventService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listForUser(String email) {
        return bookingRepository.findByUserEmailOrderByBookedAtDescIdDesc(email).stream()
                .map(BookingResponse::from)
                .toList();
    }

    @Transactional
    public BookingResponse book(Long eventId, String email, int tickets) {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        var event = eventService.reserveTickets(eventId, tickets);
        var booking = bookingRepository.save(new Booking(user, event, tickets, Instant.now()));
        return BookingResponse.from(booking);
    }
}
