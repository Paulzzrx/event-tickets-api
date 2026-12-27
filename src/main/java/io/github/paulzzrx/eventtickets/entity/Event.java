package io.github.paulzzrx.eventtickets.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String venue;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "tickets_sold", nullable = false)
    private int ticketsSold;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventStatus status;

    /**
     * Optimistic lock. Hibernate runs "UPDATE ... WHERE id = ? AND version = ?".
     * If another transaction changed the row first, 0 rows are updated and Hibernate throws
     * an ObjectOptimisticLockingFailureException, so two buyers can never both take the last seat.
     */
    @Version
    private Long version;

    protected Event() {
        // required by JPA
    }

    public Event(String name, String venue, LocalDateTime startsAt, int capacity, BigDecimal price) {
        this.name = name;
        this.venue = venue;
        this.startsAt = startsAt;
        this.capacity = capacity;
        this.price = price;
        this.ticketsSold = 0;
        this.status = EventStatus.ACTIVE;
    }

    public int getAvailableTickets() {
        return capacity - ticketsSold;
    }

    public boolean isCanceled() {
        return status == EventStatus.CANCELED;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public void setStartsAt(LocalDateTime startsAt) {
        this.startsAt = startsAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getTicketsSold() {
        return ticketsSold;
    }

    public void setTicketsSold(int ticketsSold) {
        this.ticketsSold = ticketsSold;
    }

    public EventStatus getStatus() {
        return status;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }
}
