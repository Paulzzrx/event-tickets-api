package io.github.paulzzrx.eventtickets.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Small helpers shared by the MockMvc tests (H2 database, dev profile). */
abstract class ApiTestSupport {

    static final String ADMIN_EMAIL = "admin@example.com";
    static final String ADMIN_PASSWORD = "Admin123!"; // demo seed password

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    String registerUser(String email, String password) throws Exception {
        String body = "{\"name\":\"Test User\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        return email;
    }

    String login(String email, String password) throws Exception {
        String body = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
        String json = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("token").asText();
    }

    String newUserToken() throws Exception {
        String email = registerUser(uniqueEmail(), "password123");
        return login(email, "password123");
    }

    String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    static String eventJson(String name, int capacity) {
        LocalDateTime startsAt = LocalDateTime.now().plusDays(30).truncatedTo(ChronoUnit.MINUTES);
        return "{\"name\":\"%s\",\"venue\":\"Test Hall\",\"startsAt\":\"%s\",\"capacity\":%d,\"price\":50.00}"
                .formatted(name, startsAt, capacity);
    }

    long createEvent(String adminToken, String name, int capacity) throws Exception {
        String json = mockMvc.perform(post("/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson(name, capacity)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return node.get("id").asLong();
    }

    static String quantityJson(int quantity) {
        return "{\"quantity\":%d}".formatted(quantity);
    }
}
