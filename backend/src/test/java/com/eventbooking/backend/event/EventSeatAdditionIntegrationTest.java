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
class EventSeatAdditionIntegrationTest {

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
    void adminAddsSeatsToSoldOutEvent() throws Exception {
        Long eventId = saveEvent("SEATS-SOLD-OUT", 0);
        addSeats(eventId, bearerFor("seat-admin@example.com", Role.ADMIN), "{\"seats\":50}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(eventId))
                .andExpect(jsonPath("$.seatsAvailable").value(50));
        assertEquals(50, seatsFor(eventId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.5", "null", "2147483648"})
    void rejectsInvalidQuantityWithoutChangingSeats(String seats) throws Exception {
        Long eventId = saveEvent("SEATS-INVALID", 10);
        addSeats(eventId, bearerFor("seat-admin@example.com", Role.ADMIN), "{\"seats\":" + seats + "}")
                .andExpect(status().isBadRequest());
        assertEquals(10, seatsFor(eventId));
    }

    @Test
    void rejectsInventoryOverflow() throws Exception {
        Long eventId = saveEvent("SEATS-OVERFLOW", Integer.MAX_VALUE);
        addSeats(eventId, bearerFor("seat-admin@example.com", Role.ADMIN), "{\"seats\":1}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Available seats would exceed the supported limit"));
        assertEquals(Integer.MAX_VALUE, seatsFor(eventId));
    }

    @Test
    void rejectsRegularUser() throws Exception {
        Long eventId = saveEvent("SEATS-USER", 10);
        addSeats(eventId, bearerFor("seat-user@example.com", Role.USER), "{\"seats\":1}")
                .andExpect(status().isForbidden());
        assertEquals(10, seatsFor(eventId));
    }

    @Test
    void rejectsAnonymousRequest() throws Exception {
        mockMvc.perform(post("/api/events/{id}/add-seats", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsNotFoundForMissingEvent() throws Exception {
        addSeats(Long.MAX_VALUE, bearerFor("seat-admin@example.com", Role.ADMIN), "{\"seats\":1}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Event not found"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentBookingAndSeatAdditionBothUpdateInventory() throws Exception {
        Long eventId = saveEvent("SEATS-CONCURRENT", 10);
        String admin = bearerFor("concurrent-seat-admin@example.com", Role.ADMIN);
        String buyer = bearerFor("concurrent-seat-buyer@example.com", Role.USER);
        var start = new CyclicBarrier(2);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var add = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return addSeats(eventId, admin, "{\"seats\":5}").andReturn().getResponse().getStatus();
            });
            var book = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/events/{id}/book", eventId)
                                .header(HttpHeaders.AUTHORIZATION, buyer)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"tickets\":2}"))
                        .andReturn().getResponse().getStatus();
            });

            assertEquals(200, add.get(15, TimeUnit.SECONDS));
            assertEquals(201, book.get(15, TimeUnit.SECONDS));
        }
        assertEquals(13, seatsFor(eventId));
    }

    private ResultActions addSeats(Long eventId, String bearer, String body) throws Exception {
        return mockMvc.perform(post("/api/events/{id}/add-seats", eventId)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private Long saveEvent(String code, int seats) {
        return eventRepository.save(new Event(code, "Jazz Night", "City Hall", "concert",
                Instant.now().plus(1, ChronoUnit.DAYS), new BigDecimal("19.50"), seats)).getId();
    }

    private int seatsFor(Long eventId) {
        return jdbcClient.sql("SELECT seats_available FROM events WHERE id = :id")
                .param("id", eventId)
                .query(Integer.class).single();
    }

    private String bearerFor(String email, Role role) {
        var user = new User();
        user.setName("Seat Addition Test User");
        user.setEmail(email);
        user.setPassword("unused");
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        return "Bearer " + jwtService.generateToken(email);
    }
}
