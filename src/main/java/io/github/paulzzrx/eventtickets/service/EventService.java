package io.github.paulzzrx.eventtickets.service;

import io.github.paulzzrx.eventtickets.dto.EventRequest;
import io.github.paulzzrx.eventtickets.dto.EventResponse;
import io.github.paulzzrx.eventtickets.entity.Event;
import io.github.paulzzrx.eventtickets.entity.EventStatus;
import io.github.paulzzrx.eventtickets.entity.Ticket;
import io.github.paulzzrx.eventtickets.entity.TicketStatus;
import io.github.paulzzrx.eventtickets.exception.BusinessRuleException;
import io.github.paulzzrx.eventtickets.exception.NotFoundException;
import io.github.paulzzrx.eventtickets.repository.EventRepository;
import io.github.paulzzrx.eventtickets.repository.TicketRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final Clock clock;

    public EventService(EventRepository eventRepository, TicketRepository ticketRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> findAll() {
        return eventRepository.findAllByOrderByStartsAtAsc().stream()
                .map(EventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EventResponse findById(Long id) {
        return EventResponse.from(getEvent(id));
    }

    @Transactional
    public EventResponse create(EventRequest request) {
        Event event = new Event(request.name().trim(), request.venue().trim(), request.startsAt(),
                request.capacity(), request.price());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse update(Long id, EventRequest request) {
        Event event = getEvent(id);
        if (event.isCanceled()) {
            throw new BusinessRuleException("A canceled event cannot be updated");
        }
        if (request.capacity() < event.getTicketsSold()) {
            throw new BusinessRuleException("Capacity cannot be lower than the " + event.getTicketsSold()
                    + " tickets already sold");
        }
        event.setName(request.name().trim());
        event.setVenue(request.venue().trim());
        event.setStartsAt(request.startsAt());
        event.setCapacity(request.capacity());
        event.setPrice(request.price());
        // No save() needed: the entity is managed, Hibernate writes the changes on commit.
        return EventResponse.from(event);
    }

    /** Cancels the event and refunds every active ticket, all in one transaction. */
    @Transactional
    public EventResponse cancel(Long id) {
        Event event = getEvent(id);
        if (event.isCanceled()) {
            throw new BusinessRuleException("Event is already canceled");
        }
        LocalDateTime now = now();
        List<Ticket> activeTickets = ticketRepository.findByEventIdAndStatus(id, TicketStatus.ACTIVE);
        for (Ticket ticket : activeTickets) {
            ticket.refund(now);
        }
        event.setStatus(EventStatus.CANCELED);
        event.setTicketsSold(0);
        return EventResponse.from(event);
    }

    private Event getEvent(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event " + id + " not found"));
    }

    /** Current time without nanoseconds, so the API returns exactly what the database stores. */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
