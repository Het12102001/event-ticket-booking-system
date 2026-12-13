package com.eventbooking.backend.event;

import com.eventbooking.backend.TestcontainersConfiguration;
import com.eventbooking.backend.security.JwtService;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import com.eventbooking.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TicketBookingIntegrationTest {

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
    void booksTicketsAndPersistsTheServerCalculatedPrice() throws Exception {
        Long eventId = saveEvent("BOOK-FUTURE", 5, tomorrow());
        User user = saveUser("committed-buyer@example.com", Role.USER);

        book(eventId, user, """
                {"tickets":2,"totalPrice":0}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.eventId").value(eventId))
                .andExpect(jsonPath("$.tickets").value(2))
                .andExpect(jsonPath("$.totalPrice").value(39.00))
                .andExpect(jsonPath("$.bookedAt").isNotEmpty())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertEquals(3, seatsFor(eventId));
        int storedBookings = jdbcClient.sql("""
                SELECT count(*) FROM bookings WHERE event_id = :eventId AND user_id = :userId
                  AND tickets = 2 AND total_price = 39.00 AND status = 'CONFIRMED'
                  AND booked_at IS NOT NULL
                """)
                .param("eventId", eventId)
                .param("userId", user.getId())
                .query(Integer.class).single();
        assertEquals(1, storedBookings);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.5", "null", "2147483648"})
    void rejectsInvalidQuantityWithoutChangingSeats(String tickets) throws Exception {
        Long eventId = saveEvent("BOOK-INVALID", 5, tomorrow());
        User user = saveUser("buyer@example.com", Role.USER);

        book(eventId, user, "{\"tickets\":" + tickets + "}")
                .andExpect(status().isBadRequest());
        assertEquals(5, seatsFor(eventId));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void rejectsUnavailableSeatsWithoutChangingInventory(int available) throws Exception {
        Long eventId = saveEvent("BOOK-CAPACITY", available, tomorrow());
        User user = saveUser("buyer@example.com", Role.USER);

        book(eventId, user, "{\"tickets\":2}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Not enough seats available"));
        assertEquals(available, seatsFor(eventId));
    }

    @Test
    void rejectsEventThatAlreadyStarted() throws Exception {
        Long eventId = saveEvent("BOOK-PAST", 5, Instant.now().minus(1, ChronoUnit.HOURS));
        User user = saveUser("buyer@example.com", Role.USER);

        book(eventId, user, "{\"tickets\":1}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Event has already started"));
        assertEquals(5, seatsFor(eventId));
    }

    @Test
    void returnsNotFoundForMissingEvent() throws Exception {
        User user = saveUser("buyer@example.com", Role.USER);
        book(Long.MAX_VALUE, user, "{\"tickets\":1}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Event not found"));
    }

    @Test
    void rejectsAnonymousBooking() throws Exception {
        mockMvc.perform(post("/api/events/{id}/book", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectsBookingHistoryFromEventDeletion() throws Exception {
        Long eventId = saveEvent("BOOK-DELETE", 2, tomorrow());
        User user = saveUser("buyer@example.com", Role.USER);
        User admin = saveUser("admin@example.com", Role.ADMIN);
        book(eventId, user, "{\"tickets\":1}").andExpect(status().isCreated());

        mockMvc.perform(delete("/api/events/{id}", eventId)
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(admin)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Events with bookings cannot be deleted"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentRequestsCannotBothBookTheLastSeat() throws Exception {
        Long eventId = saveEvent("BOOK-LAST-SEAT", 1, tomorrow());
        User first = saveUser("first@example.com", Role.USER);
        User second = saveUser("second@example.com", Role.USER);
        var start = new CyclicBarrier(2);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstStatus = executor.submit(() -> bookingStatusAfterBarrier(eventId, first, start));
            var secondStatus = executor.submit(() -> bookingStatusAfterBarrier(eventId, second, start));
            var statuses = List.of(firstStatus.get(15, TimeUnit.SECONDS), secondStatus.get(15, TimeUnit.SECONDS));
            assertEquals(List.of(201, 409), statuses.stream().sorted().toList());
        }

        assertEquals(0, seatsFor(eventId));
        int bookings = jdbcClient.sql("SELECT count(*) FROM bookings WHERE event_id = :eventId")
                .param("eventId", eventId)
                .query(Integer.class).single();
        assertEquals(1, bookings);
    }

    private int bookingStatusAfterBarrier(Long eventId, User user, CyclicBarrier start) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        return book(eventId, user, "{\"tickets\":1}").andReturn().getResponse().getStatus();
    }

    private ResultActions book(Long eventId, User user, String body) throws Exception {
        return mockMvc.perform(post("/api/events/{id}/book", eventId)
                .header(HttpHeaders.AUTHORIZATION, bearerFor(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String bearerFor(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private User saveUser(String email, Role role) {
        var user = new User();
        user.setName("Booking Test User");
        user.setEmail(email);
        user.setPassword("unused");
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        return userRepository.save(user);
    }

    private Long saveEvent(String code, int seats, Instant dateTime) {
        return eventRepository.save(new Event(code, "Jazz Night", "City Hall", "concert",
                dateTime, new BigDecimal("19.50"), seats)).getId();
    }

    private int seatsFor(Long eventId) {
        return jdbcClient.sql("SELECT seats_available FROM events WHERE id = :id")
                .param("id", eventId)
                .query(Integer.class).single();
    }

    private Instant tomorrow() {
        return Instant.now().plus(1, ChronoUnit.DAYS);
    }
}
