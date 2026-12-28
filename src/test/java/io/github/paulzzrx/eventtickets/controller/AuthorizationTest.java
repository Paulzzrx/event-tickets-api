package io.github.paulzzrx.eventtickets.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

/** Who can call what: 401 without/with a bad token, 403 with the wrong role. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AuthorizationTest extends ApiTestSupport {

    @Test
    void listEvents_isPublic() throws Exception {
        mockMvc.perform(get("/events"))
                .andExpect(status().isOk());
    }

    @Test
    void myTickets_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/tickets/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/tickets/me"));
    }

    @Test
    void myTickets_withInvalidToken_returns401() throws Exception {
        mockMvc.perform(get("/tickets/me").header("Authorization", "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createEvent_asUser_returns403() throws Exception {
        mockMvc.perform(post("/events")
                        .header("Authorization", "Bearer " + newUserToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson("Forbidden Event", 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void createEvent_asAdmin_returns201() throws Exception {
        mockMvc.perform(post("/events")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson("Admin Event", 10)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.availableTickets").value(10));
    }

    @Test
    void buyTickets_asAdmin_returns403() throws Exception {
        String admin = adminToken();
        long eventId = createEvent(admin, "Admin Cannot Buy", 10);

        mockMvc.perform(post("/events/{id}/tickets", eventId)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quantityJson(1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void purchaseFlow_buyUntilSoldOut_thenReturns409() throws Exception {
        long eventId = createEvent(adminToken(), "Small Show", 2);
        String user = newUserToken();

        // quantity 6 breaks the "1 to 5 per order" validation
        mockMvc.perform(post("/events/{id}/tickets", eventId)
                        .header("Authorization", "Bearer " + user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quantityJson(6)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/events/{id}/tickets", eventId)
                        .header("Authorization", "Bearer " + user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quantityJson(2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(100.00));

        mockMvc.perform(post("/events/{id}/tickets", eventId)
                        .header("Authorization", "Bearer " + user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quantityJson(1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Event is sold out"));

        mockMvc.perform(get("/tickets/me").header("Authorization", "Bearer " + user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
