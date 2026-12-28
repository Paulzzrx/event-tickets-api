package io.github.paulzzrx.eventtickets.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.paulzzrx.eventtickets.entity.Role;
import io.github.paulzzrx.eventtickets.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "test-secret-with-at-least-32-characters!!";

    private final User admin = new User("Admin", "admin@example.com", "hash", Role.ADMIN, LocalDateTime.now());

    @Test
    void generatedToken_containsEmailAndRole() {
        JwtService jwtService = new JwtService(SECRET, 60);

        Claims claims = jwtService.parseToken(jwtService.generateToken(admin));

        assertThat(claims.getSubject()).isEqualTo("admin@example.com");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(jwtService.getExpirationSeconds()).isEqualTo(3600);
    }

    @Test
    void tokenSignedWithAnotherKey_isRejected() {
        String token = new JwtService(SECRET, 60).generateToken(admin);
        JwtService otherServer = new JwtService("another-secret-with-at-least-32-chars!!!", 60);

        assertThatThrownBy(() -> otherServer.parseToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecret_failsOnStartup() {
        assertThatThrownBy(() -> new JwtService("too-short", 60))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void missingSecret_generatesRandomKeyThatStillWorks() {
        JwtService jwtService = new JwtService("", 60);

        String token = jwtService.generateToken(admin);

        assertThat(jwtService.parseToken(token).getSubject()).isEqualTo("admin@example.com");
    }
}
