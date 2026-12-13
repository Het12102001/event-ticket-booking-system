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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EventUpdateIntegrationTest {

    private static final String UPDATE_BODY = """
            {
                "eventCode": "JAZZ-UPDATED",
                "name": "Evening Jazz",
                "venue": "Main Theatre",
                "category": "concert",
                "dateTime": "2035-07-14T18:00:00Z",
                "ticketPrice": 65.00
            }
            """;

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
    void adminUpdatesEventDetailsAndPreservesSeats() throws Exception {
        Long id = saveEvent("JAZZ-01").getId();
        String body = UPDATE_BODY.replace("\"ticketPrice\": 65.00", "\"ticketPrice\": 65.00, \"seatsAvailable\": 999");

        update(id, bearerFor(Role.ADMIN), body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.eventCode").value("JAZZ-UPDATED"))
                .andExpect(jsonPath("$.name").value("Evening Jazz"))
                .andExpect(jsonPath("$.venue").value("Main Theatre"))
                .andExpect(jsonPath("$.category").value("concert"))
                .andExpect(jsonPath("$.dateTime").value("2035-07-14T18:00:00Z"))
                .andExpect(jsonPath("$.ticketPrice").value(65.00))
                .andExpect(jsonPath("$.seatsAvailable").value(20));

        Integer seats = jdbcClient.sql("""
                SELECT seats_available FROM events
                WHERE id = :id AND event_code = :code AND ticket_price = :price
                """)
                .param("id", id)
                .param("code", "JAZZ-UPDATED")
                .param("price", new BigDecimal("65.00"))
                .query(Integer.class)
                .single();
        assertEquals(20, seats);
    }

    @Test
    void allowsKeepingTheSameEventCode() throws Exception {
        Long id = saveEvent("JAZZ-UPDATED").getId();
        update(id, bearerFor(Role.ADMIN), UPDATE_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventCode").value("JAZZ-UPDATED"));
    }

    @Test
    void rejectsChangingToAnotherEventsCode() throws Exception {
        saveEvent("JAZZ-UPDATED");
        Long id = saveEvent("JAZZ-01").getId();
        update(id, bearerFor(Role.ADMIN), UPDATE_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Event code already exists"));
    }

    @Test
    void returnsNotFoundForMissingEvent() throws Exception {
        update(Long.MAX_VALUE, bearerFor(Role.ADMIN), UPDATE_BODY)
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsRegularUser() throws Exception {
        update(saveEvent("JAZZ-01").getId(), bearerFor(Role.USER), UPDATE_BODY)
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsNegativeTicketPrice() throws Exception {
        update(saveEvent("JAZZ-01").getId(), bearerFor(Role.ADMIN), UPDATE_BODY.replace("65.00", "-1.00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMissingRequiredField() throws Exception {
        update(saveEvent("JAZZ-01").getId(), bearerFor(Role.ADMIN),
                UPDATE_BODY.replace("\"venue\": \"Main Theatre\",", ""))
                .andExpect(status().isBadRequest());
    }

    private ResultActions update(Long id, String bearer, String body) throws Exception {
        return mockMvc.perform(put("/api/events/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private Event saveEvent(String code) {
        return eventRepository.save(new Event(code, "Jazz Night", "City Hall", "music",
                Instant.parse("2035-06-14T18:00:00Z"), new BigDecimal("49.50"), 20));
    }

    private String bearerFor(Role role) {
        var user = new User();
        user.setName("Event Update User");
        user.setEmail("update@example.com");
        user.setPassword("unused");
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
