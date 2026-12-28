package io.github.paulzzrx.eventtickets.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AuthControllerTest extends ApiTestSupport {

    @Test
    void register_validUser_returns201WithoutPassword() throws Exception {
        String body = "{\"name\":\"Ana\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(uniqueEmail());

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        String email = registerUser(uniqueEmail(), "password123");
        String body = "{\"name\":\"Ana\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(email);

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void register_invalidBody_returns400WithFieldErrors() throws Exception {
        String body = "{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"123\"}";

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("email")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("password")))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("name")));
    }

    @Test
    void login_validCredentials_returnsBearerToken() throws Exception {
        String email = registerUser(uniqueEmail(), "password123");
        String body = "{\"email\":\"%s\",\"password\":\"password123\"}".formatted(email);

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.token").value(not("")));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        String email = registerUser(uniqueEmail(), "password123");
        String body = "{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(email);

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }
}
