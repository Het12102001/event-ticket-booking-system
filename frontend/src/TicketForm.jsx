import { useState } from 'react';
import { bookTickets } from './api/bookings.js';
import { canBook, ticketQuantity } from './bookingRules.js';
import { expiredSessionMessage } from './useRemoteList.js';

export default function TicketForm({ event, now, token, onBooked, onSessionEnd }) {
  const [open, setOpen] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const available = canBook(event, now);

  async function submit(formEvent) {
    formEvent.preventDefault();
    if (!canBook(event, Date.now()) || pending) return;
    setError('');
    setPending(true);
    try {
      const tickets = ticketQuantity(new FormData(formEvent.currentTarget).get('tickets'), event.seatsAvailable);
      const booking = await bookTickets(event.id, tickets, token);
      onBooked(booking);
    } catch (failure) {
      if (failure.status === 401) onSessionEnd(expiredSessionMessage);
      else setError(failure.message);
    } finally {
      setPending(false);
    }
  }

  return (
    <div className="event-booking">
      {!open || !available ? (
        <button className="primary-button" type="button" disabled={!available}
          aria-label={`Book ${event.name}`} onClick={() => setOpen(true)}>
          {available ? 'Book tickets' : event.seatsAvailable === 0 ? 'Sold out' : 'Event started'}
        </button>
      ) : (
        <form className="ticket-form" aria-label={`Book ${event.name}`} onSubmit={submit}>
          <label>Tickets
            <input type="number" name="tickets" min="1" max={Math.min(event.seatsAvailable, 2147483647)}
              step="1" defaultValue="1" required />
          </label>
          <div className="flex flex-wrap gap-2">
            <button className="primary-button" type="submit" disabled={pending}>
              {pending ? 'Booking…' : 'Confirm booking'}
            </button>
            <button className="secondary-button" type="button" disabled={pending}
              onClick={() => { setError(''); setOpen(false); }}>Back</button>
          </div>
        </form>
      )}
      {error && <p className="message error-message" role="alert">{error}</p>}
    </div>
  );
}
