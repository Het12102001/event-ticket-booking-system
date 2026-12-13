package com.eventbooking.backend.event;

import com.eventbooking.backend.TestcontainersConfiguration;
import com.eventbooking.backend.security.JwtService;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import com.eventbooking.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookingCancellationIntegrationTest {

    private static final OffsetDateTime BOOKED_AT = OffsetDateTime.parse("2026-01-02T10:00:00Z");
    private static final BigDecimal ORIGINAL_TOTAL = new BigDecimal("39.00");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void ownerCancelsAndRestoresSeatsWhileKeepingOriginalBookingDetails() throws Exception {
        User owner = saveUser("cancel-owner@example.com", Role.USER);
        Long eventId = saveEvent("CANCEL-FUTURE", 5, Instant.now().plus(1, ChronoUnit.DAYS));
        Long bookingId = saveBooking(owner, eventId, "CONFIRMED");

        cancel(bookingId, owner)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.tickets").value(2))
                .andExpect(jsonPath("$.totalPrice").value(39.00))
                .andExpect(jsonPath("$.bookedAt").value(BOOKED_AT.toInstant().toString()))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(7L, seatsFor(eventId));
        assertEquals("CANCELLED", statusFor(bookingId));
        int preserved = jdbcClient.sql("""
                SELECT count(*) FROM bookings
                WHERE id = :id AND tickets = 2 AND total_price = :price AND booked_at = :bookedAt
                """)
                .param("id", bookingId)
                .param("price", ORIGINAL_TOTAL)
                .param("bookedAt", BOOKED_AT)
                .query(Integer.class).single();
        assertEquals(1, preserved);

        cancel(bookingId, owner)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Booking is already cancelled"));
        assertEquals(7L, seatsFor(eventId));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void restoresSeatsEvenAfterAdminRaisedAvailableInventoryToThePriorLimit() throws Exception {
        User owner = saveUser("cancel-capacity@example.com", Role.USER);
        Long eventId = saveEvent("CANCEL-AT-LIMIT", Integer.MAX_VALUE, Instant.now().plus(1, ChronoUnit.DAYS));
        Long bookingId = saveBooking(owner, eventId, "CONFIRMED");

        cancel(bookingId, owner).andExpect(status().isOk());
        assertEquals((long) Integer.MAX_VALUE + 2, seatsFor(eventId));
    }

    @Test
    void forbidsEvenAnAdminFromCancellingAnotherUsersBooking() throws Exception {
        User owner = saveUser("cancel-owner-test@example.com", Role.USER);
        User admin = saveUser("cancel-admin@example.com", Role.ADMIN);
        Long eventId = saveEvent("CANCEL-OTHER", 5, Instant.now().plus(1, ChronoUnit.DAYS));
        Long bookingId = saveBooking(owner, eventId, "CONFIRMED");

        cancel(bookingId, admin).andExpect(status().isForbidden());
        assertEquals(5L, seatsFor(eventId));
        assertEquals("CONFIRMED", statusFor(bookingId));
    }

    @Test
    void rejectsCancellationAfterEventStarts() throws Exception {
        User owner = saveUser("cancel-past@example.com", Role.USER);
        Long eventId = saveEvent("CANCEL-PAST", 5, Instant.now().minus(1, ChronoUnit.HOURS));
        Long bookingId = saveBooking(owner, eventId, "CONFIRMED");

        cancel(bookingId, owner)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Event has already started"));
        assertEquals(5L, seatsFor(eventId));
        assertEquals("CONFIRMED", statusFor(bookingId));
    }

    @Test
    void returnsNotFoundForMissingBooking() throws Exception {
        cancel(Long.MAX_VALUE, saveUser("cancel-missing@example.com", Role.USER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking not found"));
    }

    @Test
    void rejectsAnonymousRequests() throws Exception {
        mockMvc.perform(post("/api/bookings/{id}/cancel", 1)).andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void simultaneousCancellationsRestoreSeatsOnce() throws Exception {
        User owner = saveUser("cancel-concurrent@example.com", Role.USER);
        Long eventId = saveEvent("CANCEL-CONCURRENT", 5, Instant.now().plus(1, ChronoUnit.DAYS));
        Long bookingId = saveBooking(owner, eventId, "CONFIRMED");
        var start = new CyclicBarrier(2);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> cancelAfterBarrier(bookingId, owner, start));
            var second = executor.submit(() -> cancelAfterBarrier(bookingId, owner, start));
            var statuses = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(List.of(200, 409), statuses.stream().sorted().toList());
        }

        assertEquals(7L, seatsFor(eventId));
        assertEquals("CANCELLED", statusFor(bookingId));
    }

    private int cancelAfterBarrier(Long bookingId, User owner, CyclicBarrier start) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        return cancel(bookingId, owner).andReturn().getResponse().getStatus();
    }

    private ResultActions cancel(Long bookingId, User user) throws Exception {
        return mockMvc.perform(post("/api/bookings/{id}/cancel", bookingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user.getEmail())));
    }

    private User saveUser(String email, Role role) {
        var user = new User();
        user.setName("Cancellation Test User");
        user.setEmail(email);
        user.setPassword("unused");
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        return userRepository.save(user);
    }

    private Long saveEvent(String code, int seats, Instant dateTime) {
        return eventRepository.save(new Event(code, "Jazz Night", "City Hall", "concert",
                dateTime, new BigDecimal("29.50"), seats)).getId();
    }

    private Long saveBooking(User user, Long eventId, String status) {
        return jdbcClient.sql("""
                INSERT INTO bookings (user_id, event_id, tickets, total_price, booked_at, status)
                VALUES (:userId, :eventId, 2, :price, :bookedAt, :status) RETURNING id
                """)
                .param("userId", user.getId())
                .param("eventId", eventId)
                .param("price", ORIGINAL_TOTAL)
                .param("bookedAt", BOOKED_AT)
                .param("status", status)
                .query(Long.class).single();
    }

    private long seatsFor(Long eventId) {
        return jdbcClient.sql("SELECT seats_available FROM events WHERE id = :id")
                .param("id", eventId)
                .query(Long.class).single();
    }

    private String statusFor(Long bookingId) {
        return jdbcClient.sql("SELECT status FROM bookings WHERE id = :id")
                .param("id", bookingId)
                .query(String.class).single();
    }
}
