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

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EventCreationIntegrationTest {

    private static final String EVENT_BODY = """
            {
                "eventCode": "JAZZ-01",
                "name": "Jazz Night",
                "venue": "City Hall",
                "category": "concert",
                "dateTime": "2035-06-14T18:00:00Z",
                "ticketPrice": 49.50,
                "seatsAvailable": 120
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void adminCanCreateEvent() throws Exception {
        createEvent(bearerFor(Role.ADMIN), EVENT_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.eventCode").value("JAZZ-01"))
                .andExpect(jsonPath("$.name").value("Jazz Night"))
                .andExpect(jsonPath("$.venue").value("City Hall"))
                .andExpect(jsonPath("$.category").value("concert"))
                .andExpect(jsonPath("$.dateTime").value("2035-06-14T18:00:00Z"))
                .andExpect(jsonPath("$.ticketPrice").value(49.50))
                .andExpect(jsonPath("$.seatsAvailable").value(120));

        Integer seats = jdbcClient.sql("SELECT seats_available FROM events WHERE event_code = :code")
                .param("code", "JAZZ-01")
                .query(Integer.class)
                .single();
        assertEquals(120, seats);
    }

    @Test
    void rejectsDuplicateEventCodeWithClearError() throws Exception {
        String bearer = bearerFor(Role.ADMIN);
        createEvent(bearer, EVENT_BODY).andExpect(status().isCreated());

        createEvent(bearer, EVENT_BODY.replace("Jazz Night", "Another Event"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Event code already exists"));
    }

    @Test
    void rejectsRegularUser() throws Exception {
        createEvent(bearerFor(Role.USER), EVENT_BODY).andExpect(status().isForbidden());
    }

    @Test
    void rejectsNegativeSeatCount() throws Exception {
        createEvent(bearerFor(Role.ADMIN), EVENT_BODY.replace("120", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsFractionalSeatCount() throws Exception {
        createEvent(bearerFor(Role.ADMIN), EVENT_BODY.replace("120", "1.5"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsNegativeTicketPrice() throws Exception {
        createEvent(bearerFor(Role.ADMIN), EVENT_BODY.replace("49.50", "-1.00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMissingRequiredField() throws Exception {
        createEvent(bearerFor(Role.ADMIN), EVENT_BODY.replace("\"venue\": \"City Hall\",", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsUpcomingEventsInDateOrderForRegularUser() throws Exception {
        String admin = bearerFor(Role.ADMIN);
        Instant now = Instant.now();
        createEvent(admin, eventAt("LATER", now.plus(2, ChronoUnit.DAYS)))
                .andExpect(status().isCreated());
        createEvent(admin, eventAt("PAST", now.minus(1, ChronoUnit.DAYS)))
                .andExpect(status().isCreated());
        createEvent(admin, eventAt("SOON", now.plus(1, ChronoUnit.DAYS)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/events").header(HttpHeaders.AUTHORIZATION, bearerFor(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].eventCode").value("SOON"))
                .andExpect(jsonPath("$[1].eventCode").value("LATER"));
    }

    @Test
    void rejectsAnonymousEventListing() throws Exception {
        mockMvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanListPastAndUpcomingEventsForManagement() throws Exception {
        String admin = bearerFor(Role.ADMIN);
        Instant now = Instant.now();
        createEvent(admin, eventAt("ADMIN-PAST", now.minus(1, ChronoUnit.DAYS)))
                .andExpect(status().isCreated());
        createEvent(admin, eventAt("ADMIN-FUTURE", now.plus(1, ChronoUnit.DAYS)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/events/admin").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].eventCode").value("ADMIN-FUTURE"))
                .andExpect(jsonPath("$[1].eventCode").value("ADMIN-PAST"));
    }

    @Test
    void rejectsRegularUserFromManagementListing() throws Exception {
        mockMvc.perform(get("/api/events/admin")
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(Role.USER)))
                .andExpect(status().isForbidden());
    }

    private String eventAt(String code, Instant dateTime) {
        return EVENT_BODY.replace("JAZZ-01", code)
                .replace("2035-06-14T18:00:00Z", dateTime.toString());
    }

    private ResultActions createEvent(String bearer, String body) throws Exception {
        return mockMvc.perform(post("/api/events")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String bearerFor(Role role) {
        var user = new User();
        user.setName("Event Test User");
        user.setEmail("events-" + role.name() + "@example.com");
        user.setPassword("unused");
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
