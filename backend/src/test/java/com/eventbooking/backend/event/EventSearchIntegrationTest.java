package com.eventbooking.backend.event;

import com.eventbooking.backend.TestcontainersConfiguration;
import com.eventbooking.backend.security.JwtService;
import com.eventbooking.backend.user.entity.User;
import com.eventbooking.backend.user.enums.Role;
import com.eventbooking.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EventSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;

    private LocalDate searchDate;
    private String bearer;

    @BeforeEach
    void setUp() {
        var user = new User();
        user.setName("Event Search User");
        user.setEmail("search@example.com");
        user.setPassword("unused");
        user.setRole(Role.USER);
        user.setCreatedAt(Instant.now());
        userRepository.save(user);
        bearer = "Bearer " + jwtService.generateToken(user.getEmail());

        searchDate = LocalDate.now(ZoneOffset.UTC).plusDays(2);
        saveEvent("LATE", "Jazz Festival", "City Hall", "concert", searchDate.plusDays(1), 0, "50");
        saveEvent("EARLY", "Jazz Night", "City Hall", "concert", searchDate, 0, "50");
        saveEvent("END", "Jazz Evening", "City Hall", "Concert", searchDate, 86399, "50");
        saveEvent("BEFORE", "Jazz Preview", "City Hall", "concert", searchDate.minusDays(1), 0, "50");
        saveEvent("PAST", "Jazz Archive", "City Hall", "concert", searchDate.minusDays(4), 0, "50");
        saveEvent("OTHER", "Football", "Field Arena", "sports", searchDate, 0, "20");
        saveEvent("SUBCATEGORY", "Folk Showcase", "Theatre", "concert-series", searchDate, 0, "80");
    }

    @ParameterizedTest
    @CsvSource({
            "name, ALL, OTHER",
            "venue, ARE, OTHER",
            "category, SPORTS, OTHER",
            "category, CONCERT-SERIES, SUBCATEGORY",
            "minPrice, 80, SUBCATEGORY",
            "maxPrice, 20, OTHER"
    })
    void appliesIndividualFilters(String parameter, String value, String expectedCode) throws Exception {
        mockMvc.perform(search().param(parameter, value))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].eventCode").value(expectedCode));
    }

    @Test
    void combinesFiltersAndIncludesBothDateBoundaries() throws Exception {
        mockMvc.perform(search()
                        .param("name", "jAzZ")
                        .param("venue", "cItY")
                        .param("category", "CONCERT")
                        .param("startDate", searchDate.toString())
                        .param("endDate", searchDate.toString())
                        .param("minPrice", "50.00")
                        .param("maxPrice", "50.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].eventCode").value("EARLY"))
                .andExpect(jsonPath("$[1].eventCode").value("END"));
    }

    @Test
    void excludesPastEventsEvenWhenTheTextMatches() throws Exception {
        mockMvc.perform(search().param("name", "jazz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].eventCode").value("BEFORE"))
                .andExpect(jsonPath("$[3].eventCode").value("LATE"));
    }

    @Test
    void returnsEmptyListWhenFiltersDoNotMatchTogether() throws Exception {
        mockMvc.perform(search().param("name", "Jazz").param("venue", "Arena"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void categoryMatchesExactly() throws Exception {
        mockMvc.perform(search().param("category", "concert"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void treatsSearchTextAsLiteral() throws Exception {
        mockMvc.perform(search().param("name", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @CsvSource({"minPrice, -1", "maxPrice, -1"})
    void rejectsNegativePrices(String parameter, String value) throws Exception {
        mockMvc.perform(search().param(parameter, value)).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvertedPriceRange() throws Exception {
        mockMvc.perform(search().param("minPrice", "51").param("maxPrice", "50"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvertedDateRange() throws Exception {
        mockMvc.perform(search().param("startDate", searchDate.plusDays(1).toString())
                        .param("endDate", searchDate.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAnonymousSearch() throws Exception {
        mockMvc.perform(get("/api/events/search")).andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder search() {
        return get("/api/events/search").header(HttpHeaders.AUTHORIZATION, bearer);
    }

    private void saveEvent(String code, String name, String venue, String category,
                           LocalDate date, long secondsAfterMidnight, String price) {
        Instant dateTime = date.atStartOfDay().toInstant(ZoneOffset.UTC).plusSeconds(secondsAfterMidnight);
        eventRepository.save(new Event(code, name, venue, category, dateTime, new BigDecimal(price), 10));
    }
}
