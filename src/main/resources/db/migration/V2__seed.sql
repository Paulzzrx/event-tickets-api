-- Demo data. The admin password is "Admin123!" (DEMO ONLY: change it before any real deployment).
-- The value below is its BCrypt hash, the plain password is never stored.
INSERT INTO users (name, email, password, role, created_at)
VALUES ('Admin', 'admin@example.com',
        '$2a$10$o.DntEq8PMEYTPkf/Tc76e151UMvvTn1LePKoYvV3xPyZh/cQ7sZa',
        'ADMIN', CURRENT_TIMESTAMP);

INSERT INTO events (name, venue, starts_at, capacity, price, tickets_sold, status, version)
VALUES ('Spring Boot Conference', 'Sao Paulo Expo', TIMESTAMP '2027-06-10 09:00:00', 300, 150.00, 0, 'ACTIVE', 0),
       ('Indie Rock Night', 'Audio Club', TIMESTAMP '2027-08-21 21:00:00', 120, 80.00, 0, 'ACTIVE', 0);
