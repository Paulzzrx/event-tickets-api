package io.github.paulzzrx.eventtickets.integration;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base class for tests against a REAL PostgreSQL started in Docker by Testcontainers.
 * Tagged "integration": skipped by a normal ./mvnw verify, run in CI with -Pintegration.
 * One container is started for all integration tests (singleton pattern) and
 * Testcontainers removes it when the JVM exits.
 */
@Tag("integration")
@SpringBootTest
abstract class AbstractPostgresIT {

    @ServiceConnection // Spring Boot points the datasource to this container automatically
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    static {
        POSTGRES.start();
    }
}
