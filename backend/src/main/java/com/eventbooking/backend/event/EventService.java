package com.eventbooking.backend.event;

import com.eventbooking.backend.exception.DuplicateEventCodeException;
import com.eventbooking.backend.exception.EventConflictException;
import com.eventbooking.backend.exception.EventNotFoundException;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class EventService {

    private final EventRepository eventRepository;

    EventService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    public List<Event> listUpcoming() {
        return eventRepository.findByDateTimeAfterOrderByDateTimeAscIdAsc(Instant.now());
    }

    public List<Event> listManagedEvents() {
        return eventRepository.findAll(Sort.by(Sort.Direction.DESC, "dateTime", "id"));
    }

    public List<Event> search(EventSearchRequest filters) {
        Instant now = Instant.now();
        Specification<Event> matchesFilters = (event, query, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            Expression<Instant> dateTime = event.get("dateTime");
            conditions.add(criteria.greaterThan(dateTime, now));

            if (filters.name() != null && !filters.name().isBlank()) {
                conditions.add(containsIgnoreCase(criteria, event.get("name"), filters.name()));
            }
            if (filters.venue() != null && !filters.venue().isBlank()) {
                conditions.add(containsIgnoreCase(criteria, event.get("venue"), filters.venue()));
            }
            if (filters.category() != null && !filters.category().isBlank()) {
                conditions.add(criteria.equal(criteria.lower(event.get("category")),
                        criteria.lower(criteria.literal(filters.category().strip()))));
            }
            if (filters.startDate() != null) {
                Instant start = filters.startDate().atStartOfDay().toInstant(ZoneOffset.UTC);
                conditions.add(criteria.greaterThanOrEqualTo(dateTime, start));
            }
            if (filters.endDate() != null) {
                Instant endExclusive = filters.endDate().atStartOfDay().toInstant(ZoneOffset.UTC)
                        .plus(1, ChronoUnit.DAYS);
                conditions.add(criteria.lessThan(dateTime, endExclusive));
            }
            if (filters.minPrice() != null) {
                conditions.add(criteria.ge(event.get("ticketPrice"), filters.minPrice()));
            }
            if (filters.maxPrice() != null) {
                conditions.add(criteria.le(event.get("ticketPrice"), filters.maxPrice()));
            }

            return criteria.and(conditions.toArray(Predicate[]::new));
        };
        return eventRepository.findAll(matchesFilters, Sort.by("dateTime", "id"));
    }

    private Predicate containsIgnoreCase(CriteriaBuilder criteria, Expression<String> field, String text) {
        return criteria.gt(criteria.locate(criteria.lower(field),
                criteria.lower(criteria.literal(text.strip()))), 0);
    }

    public Event create(CreateEventRequest request) {
        var event = new Event(request.eventCode(), request.name(), request.venue(),
                request.category(), request.dateTime(),
                request.ticketPrice(), request.seatsAvailable().intValueExact());
        return saveEvent(event);
    }

    @Transactional
    public Event update(Long id, UpdateEventRequest request) {
        Event event = eventRepository.findById(id).orElseThrow(EventNotFoundException::new);
        event.updateDetails(request.eventCode(), request.name(), request.venue(),
                request.category(), request.dateTime(), request.ticketPrice());
        return saveEvent(event);
    }

    @Transactional
    public Event addSeats(Long id, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Seat quantity must be positive");
        }
        Event event = findForInventoryUpdate(id);
        if (quantity > Integer.MAX_VALUE - event.getSeatsAvailable()) {
            throw new EventConflictException("Available seats would exceed the supported limit");
        }
        event.addSeats(quantity);
        return saveEvent(event);
    }

    @Transactional
    public void delete(Long id) {
        try {
            if (eventRepository.deleteEventById(id) == 0) {
                throw new EventNotFoundException();
            }
        } catch (DataIntegrityViolationException exception) {
            if (violatesConstraint(exception, "fk_bookings_event")) {
                throw new EventConflictException("Events with bookings cannot be deleted", exception);
            }
            throw exception;
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Event reserveTickets(Long id, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Ticket quantity must be positive");
        }
        Event event = findForInventoryUpdate(id);
        requireNotStarted(event);
        if (quantity > event.getSeatsAvailable()) {
            throw new EventConflictException("Not enough seats available");
        }
        event.reserveSeats(quantity);
        return event;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void restoreTickets(Long id, int quantity) {
        Event event = findForInventoryUpdate(id);
        requireNotStarted(event);
        event.addSeats(quantity);
    }

    private void requireNotStarted(Event event) {
        if (!event.getDateTime().isAfter(Instant.now())) {
            throw new EventConflictException("Event has already started");
        }
    }

    private Event findForInventoryUpdate(Long id) {
        return eventRepository.findByIdForUpdate(id).orElseThrow(EventNotFoundException::new);
    }

    private Event saveEvent(Event event) {
        try {
            return eventRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException exception) {
            if (violatesConstraint(exception, "uk_events_event_code")) {
                throw new DuplicateEventCodeException(exception);
            }
            throw exception;
        }
    }

    private boolean violatesConstraint(DataIntegrityViolationException exception, String constraint) {
        return exception.getCause() instanceof ConstraintViolationException violation
                && constraint.equals(violation.getConstraintName());
    }
}
