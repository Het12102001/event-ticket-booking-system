package com.eventbooking.backend.event;

import com.eventbooking.backend.exception.DuplicateEventCodeException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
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

    public Event create(CreateEventRequest request) {
        var event = new Event(request.eventCode().strip(), request.name().strip(),
                request.venue().strip(), request.category().strip(), request.dateTime(),
                request.ticketPrice(), request.seatsAvailable().intValueExact());
        try {
            return eventRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "uk_events_event_code".equals(violation.getConstraintName())) {
                throw new DuplicateEventCodeException(exception);
            }
            throw exception;
        }
    }
}
