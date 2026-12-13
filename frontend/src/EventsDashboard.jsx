import { useEffect, useState } from 'react';
import { searchEvents } from './api/events.js';
import EventSearchForm from './EventSearchForm.jsx';
import { formatPrice, formatSchedule } from './format.js';
import TicketForm from './TicketForm.jsx';
import { useCurrentTime } from './useCurrentTime.js';
import { expiredSessionMessage } from './useRemoteList.js';

const dayFormat = new Intl.DateTimeFormat(undefined, { day: 'numeric' });
const monthFormat = new Intl.DateTimeFormat(undefined, { month: 'short' });
function EventCard({ event, ...bookingProps }) {
  const soldOut = event.seatsAvailable === 0;
  const start = new Date(event.dateTime);
  return (
    <li className="event-card flex flex-col">
      <div className="event-card-top flex items-start justify-between gap-3">
        <div className="event-date" aria-hidden="true">
          <span>{dayFormat.format(start)}</span>
          <span>{monthFormat.format(start)}</span>
        </div>
        <span className="event-category">{event.category}</span>
      </div>
      <div className="event-card-body grow">
        <h2>{event.name}</h2>
        <p>{event.venue}</p>
        <time dateTime={event.dateTime}>{formatSchedule(event.dateTime)}</time>
      </div>
      <div className="event-card-footer flex items-center justify-between gap-3">
        <div><strong>{formatPrice(event.ticketPrice)}</strong>
          {event.ticketPrice !== 0 && <small> per ticket</small>}
        </div>
        <span className={soldOut ? 'seat-status sold-out' : 'seat-status'}>
          {soldOut ? 'Sold out' : `${event.seatsAvailable.toLocaleString()} ${event.seatsAvailable === 1 ? 'seat' : 'seats'} left`}
        </span>
      </div>
      <TicketForm event={event} {...bookingProps} />
    </li>
  );
}

export default function EventsDashboard({ session, onSessionEnd }) {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const [filters, setFilters] = useState({});
  const [notice, setNotice] = useState('');
  const now = useCurrentTime();
  const filtered = Object.keys(filters).length > 0;

  useEffect(() => {
    const controller = new AbortController();
    searchEvents(session.token, filters, controller.signal)
      .then((upcoming) => {
        if (controller.signal.aborted) return;
        setEvents(upcoming);
        setLoading(false);
      })
      .catch((failure) => {
        if (controller.signal.aborted) return;
        if (failure.status === 401) {
          onSessionEnd(expiredSessionMessage);
          return;
        }
        setError(failure.message);
        setLoading(false);
      });
    return () => controller.abort();
  }, [attempt, filters, onSessionEnd, session.token]);

  function applyFilters(nextFilters) {
    setNotice('');
    setError('');
    setLoading(true);
    setFilters(nextFilters);
  }

  function retry() {
    setError('');
    setLoading(true);
    setAttempt((previous) => previous + 1);
  }

  function booked(booking) {
    setNotice(`Booking confirmed for ${booking.eventName}. ${booking.tickets} ${booking.tickets === 1 ? 'ticket' : 'tickets'} booked.`);
    retry();
  }

  return (
      <main>
        <div className="dashboard-hero">
          <div className="dashboard-width">
            <h1>Upcoming events</h1>
          </div>
        </div>
        <div className="dashboard-width">
          <EventSearchForm onSearch={applyFilters} />
          {notice && <p className="message success-message" role="status">{notice}</p>}
        </div>
        <section className="dashboard-width dashboard-results" aria-label="Upcoming events" aria-busy={loading}>
          {loading && <p className="dashboard-state" role="status">{filtered ? 'Searching events…' : 'Loading upcoming events…'}</p>}
          {!loading && error && (
            <div className="dashboard-state">
              <p role="alert">{error}</p>
              <button className="secondary-button mt-4" type="button" onClick={retry}>Try again</button>
            </div>
          )}
          {!loading && !error && events.length === 0 && (
            <p className="dashboard-state">{filtered ? 'No events match these filters.' : 'No upcoming events yet.'}</p>
          )}
          {!loading && !error && events.length > 0 && (
            <ul className="event-grid grid" role="list">
              {events.map((event) => <EventCard key={event.id} event={event} now={now}
                token={session.token} onBooked={booked} onSessionEnd={onSessionEnd} />)}
            </ul>
          )}
        </section>
      </main>
  );
}
