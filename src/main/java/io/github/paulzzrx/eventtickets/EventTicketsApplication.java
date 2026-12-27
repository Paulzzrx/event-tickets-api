package io.github.paulzzrx.eventtickets;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// Users live in our own table and log in through /auth/login, so we turn off
// Spring Boot's default in-memory user (and its generated password log line).
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class EventTicketsApplication {

    public static void main(String[] args) {
        SpringApplication.run(EventTicketsApplication.class, args);
    }
}
