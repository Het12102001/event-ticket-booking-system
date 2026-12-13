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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EventDeletionIntegrationTest {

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
    void adminDeletesOnlyTheRequestedEvent() throws Exception {
        Long target = saveEvent("DELETE-TARGET");
        Long other = saveEvent("DELETE-OTHER");
        String bearer = bearerFor(Role.ADMIN);

        mockMvc.perform(delete("/api/events/{id}", target).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertEquals(0, countEventsWithId(target));
        assertEquals(1, countEventsWithId(other));
        mockMvc.perform(delete("/api/events/{id}", target).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Event not found"));
    }

    @Test
    void returnsNotFoundForUnknownEvent() throws Exception {
        mockMvc.perform(delete("/api/events/{id}", Long.MAX_VALUE)
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(Role.ADMIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Event not found"));
    }

    @Test
    void rejectsRegularUserAndPreservesEvent() throws Exception {
        Long id = saveEvent("DELETE-USER");
        mockMvc.perform(delete("/api/events/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearerFor(Role.USER)))
                .andExpect(status().isForbidden());
        assertEquals(1, countEventsWithId(id));
    }

    @Test
    void rejectsAnonymousRequest() throws Exception {
        mockMvc.perform(delete("/api/events/{id}", 1)).andExpect(status().isUnauthorized());
    }

    private Long saveEvent(String code) {
        return eventRepository.save(new Event(code, "Jazz Night", "City Hall", "concert",
                Instant.parse("2035-06-14T18:00:00Z"), new BigDecimal("49.50"), 20)).getId();
    }

    private int countEventsWithId(Long id) {
        return jdbcClient.sql("SELECT count(*) FROM events WHERE id = :id")
                .param("id", id)
                .query(Integer.class)
                .single();
    }

    private String bearerFor(Role role) {
        var user = new User();
        user.setName("Event Deletion User");
        user.setEmail("delete@example.com");
        user.setPassword("unused");
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
