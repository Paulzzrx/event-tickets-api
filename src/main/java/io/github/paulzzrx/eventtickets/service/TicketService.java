package io.github.paulzzrx.eventtickets.service;

import io.github.paulzzrx.eventtickets.dto.TicketResponse;
import io.github.paulzzrx.eventtickets.entity.Event;
import io.github.paulzzrx.eventtickets.entity.Ticket;
import io.github.paulzzrx.eventtickets.entity.TicketStatus;
import io.github.paulzzrx.eventtickets.entity.User;
import io.github.paulzzrx.eventtickets.exception.BusinessRuleException;
import io.github.paulzzrx.eventtickets.exception.ConflictException;
import io.github.paulzzrx.eventtickets.exception.NotFoundException;
import io.github.paulzzrx.eventtickets.repository.EventRepository;
import io.github.paulzzrx.eventtickets.repository.TicketRepository;
import io.github.paulzzrx.eventtickets.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

    public static final int MAX_TICKETS_PER_ORDER = 5;
    public static final int CANCELLATION_DEADLINE_HOURS = 48;

    private final TicketRepository ticketRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public TicketService(TicketRepository ticketRepository, EventRepository eventRepository,
                         UserRepository userRepository, Clock clock) {
        this.ticketRepository = ticketRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Buys tickets. Everything runs in ONE transaction: the event's ticketsSold and the new ticket
     * are saved together or not at all. If two buyers update the same event at the same time,
     * the @Version column makes the second commit fail (409) instead of overselling.
     */
    @Transactional
    public TicketResponse buy(String userEmail, Long eventId, int quantity) {
        if (quantity < 1 || quantity > MAX_TICKETS_PER_ORDER) {
            throw new BusinessRuleException("quantity must be between 1 and " + MAX_TICKETS_PER_ORDER);
        }
        User user = getUser(userEmail);
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event " + eventId + " not found"));
        LocalDateTime now = now();

        if (event.isCanceled()) {
            throw new BusinessRuleException("Event is canceled");
        }
        if (!event.getStartsAt().isAfter(now)) {
            throw new BusinessRuleException("Event has already started or finished");
        }
        if (event.getAvailableTickets() == 0) {
            throw new ConflictException("Event is sold out");
        }
        if (quantity > event.getAvailableTickets()) {
            throw new ConflictException("Only " + event.getAvailableTickets() + " tickets left");
        }

        event.setTicketsSold(event.getTicketsSold() + quantity);
        BigDecimal total = event.getPrice().multiply(BigDecimal.valueOf(quantity));
        Ticket ticket = ticketRepository.save(new Ticket(event, user, quantity, total, now));
        return TicketResponse.from(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> findMyTickets(String userEmail) {
        User user = getUser(userEmail);
        return ticketRepository.findByUserIdOrderByPurchasedAtDesc(user.getId()).stream()
                .map(TicketResponse::from)
                .toList();
    }

    /** The buyer can cancel (and get a refund) until 48 hours before the event starts. */
    @Transactional
    public TicketResponse cancel(String userEmail, Long ticketId) {
        User user = getUser(userEmail);
        // Searching by id AND user: someone else's ticket looks like "not found" (no data leak).
        Ticket ticket = ticketRepository.findByIdAndUserId(ticketId, user.getId())
                .orElseThrow(() -> new NotFoundException("Ticket " + ticketId + " not found"));

        if (ticket.getStatus() == TicketStatus.REFUNDED) {
            throw new BusinessRuleException("Ticket is already refunded");
        }
        LocalDateTime now = now();
        Event event = ticket.getEvent();
        LocalDateTime deadline = event.getStartsAt().minusHours(CANCELLATION_DEADLINE_HOURS);
        if (now.isAfter(deadline)) {
            throw new BusinessRuleException("Tickets can only be canceled up to "
                    + CANCELLATION_DEADLINE_HOURS + " hours before the event");
        }

        // Give the seats back and mark the ticket as refunded (same transaction).
        event.setTicketsSold(event.getTicketsSold() - ticket.getQuantity());
        ticket.refund(now);
        return TicketResponse.from(ticket);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    /** Current time without nanoseconds, so the API returns exactly what the database stores. */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
