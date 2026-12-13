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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class MyBookingsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void listsOnlyTheCurrentUsersBookingsNewestFirstIncludingCancelledHistory() throws Exception {
        User user = saveUser("my-bookings@example.com");
        User other = saveUser("other-bookings@example.com");
        Event event = eventRepository.save(new Event("MY-BOOKINGS", "Jazz Night", "City Hall", "concert",
                Instant.parse("2035-06-14T18:00:00Z"), new BigDecimal("29.50"), 10));

        Long earlier = saveBooking(user, event, "2026-01-01T10:00:00Z", "CANCELLED");
        Long later = saveBooking(user, event, "2026-01-02T10:00:00Z", "CONFIRMED");
        saveBooking(other, event, "2026-01-03T10:00:00Z", "CONFIRMED");

        mockMvc.perform(get("/api/bookings/me").header(HttpHeaders.AUTHORIZATION, bearerFor(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(later))
                .andExpect(jsonPath("$[0].eventId").value(event.getId()))
                .andExpect(jsonPath("$[0].eventName").value("Jazz Night"))
                .andExpect(jsonPath("$[0].eventDateTime").value("2035-06-14T18:00:00Z"))
                .andExpect(jsonPath("$[0].tickets").value(2))
                .andExpect(jsonPath("$[0].totalPrice").value(39.00))
                .andExpect(jsonPath("$[0].bookedAt").value("2026-01-02T10:00:00Z"))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$[1].id").value(earlier))
                .andExpect(jsonPath("$[1].status").value("CANCELLED"));
    }

    @Test
    void returnsEmptyListWhenTheUserHasNoBookings() throws Exception {
        User user = saveUser("no-bookings@example.com");
        mockMvc.perform(get("/api/bookings/me").header(HttpHeaders.AUTHORIZATION, bearerFor(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsAnonymousRequests() throws Exception {
        mockMvc.perform(get("/api/bookings/me")).andExpect(status().isUnauthorized());
    }

    private User saveUser(String email) {
        var user = new User();
        user.setName("My Bookings Test User");
        user.setEmail(email);
        user.setPassword("unused");
        user.setRole(Role.USER);
        user.setCreatedAt(Instant.now());
        return userRepository.save(user);
    }

    private Long saveBooking(User user, Event event, String bookedAt, String status) {
        return jdbcClient.sql("""
                INSERT INTO bookings (user_id, event_id, tickets, total_price, booked_at, status)
                VALUES (:userId, :eventId, 2, 39.00, :bookedAt, :status) RETURNING id
                """)
                .param("userId", user.getId())
                .param("eventId", event.getId())
                .param("bookedAt", OffsetDateTime.parse(bookedAt))
                .param("status", status)
                .query(Long.class).single();
    }

    private String bearerFor(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
