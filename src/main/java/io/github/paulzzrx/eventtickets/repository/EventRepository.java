package io.github.paulzzrx.eventtickets.repository;

import io.github.paulzzrx.eventtickets.entity.Event;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {

    List<Event> findAllByOrderByStartsAtAsc();
}
