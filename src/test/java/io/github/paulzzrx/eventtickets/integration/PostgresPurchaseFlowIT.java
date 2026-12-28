package io.github.paulzzrx.eventtickets.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.paulzzrx.eventtickets.repository.EventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Full HTTP flow on PostgreSQL: Flyway migrations + seed admin + purchase + sold out. */
@AutoConfigureMockMvc
class PostgresPurchaseFlowIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EventRepository eventRepository;

    @Test
    void flywaySeed_createsAdminAndDemoEvents() {
        assertThat(eventRepository.count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void registerLoginBuy_untilSoldOut() throws Exception {
        String adminToken = login("admin@example.com", "Admin123!");

        String startsAt = LocalDateTime.now().plusDays(10).truncatedTo(ChronoUnit.MINUTES).toString();
        String eventBody = "{\"name\":\"PG Show\",\"venue\":\"Hall\",\"startsAt\":\"%s\",\"capacity\":3,\"price\":20.00}"
                .formatted(startsAt);
        String eventJson = mockMvc.perform(post("/events").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(eventBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long eventId = objectMapper.readTree(eventJson).get("id").asLong();

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bia\",\"email\":\"bia@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        String userToken = login("bia@example.com", "password123");

        mockMvc.perform(post("/events/{id}/tickets", eventId).header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(60.00));

        mockMvc.perform(post("/events/{id}/tickets", eventId).header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isConflict());

        assertThat(eventRepository.findById(eventId).orElseThrow().getTicketsSold()).isEqualTo(3);
    }

    private String login(String email, String password) throws Exception {
        String json = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("token").asText();
    }
}
