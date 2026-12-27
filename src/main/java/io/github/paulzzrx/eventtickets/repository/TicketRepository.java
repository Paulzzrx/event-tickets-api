package io.github.paulzzrx.eventtickets.repository;

import io.github.paulzzrx.eventtickets.entity.Ticket;
import io.github.paulzzrx.eventtickets.entity.TicketStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    /** Loads the event together with each ticket (one query instead of N+1). */
    @EntityGraph(attributePaths = "event")
    List<Ticket> findByUserIdOrderByPurchasedAtDesc(Long userId);

    /** Only returns the ticket if it belongs to that user. */
    @EntityGraph(attributePaths = "event")
    Optional<Ticket> findByIdAndUserId(Long id, Long userId);

    List<Ticket> findByEventIdAndStatus(Long eventId, TicketStatus status);
}
