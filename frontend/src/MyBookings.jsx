import { useState } from 'react';
import { cancelBooking, listBookings } from './api/bookings.js';
import { canCancel } from './bookingRules.js';
import { formatPrice, formatSchedule } from './format.js';
import { useCurrentTime } from './useCurrentTime.js';
import { expiredSessionMessage, useRemoteList } from './useRemoteList.js';

export default function MyBookings({ session, onSessionEnd }) {
  const { items, loading, error, refresh } = useRemoteList(listBookings, session.token, onSessionEnd);
  const [pendingId, setPendingId] = useState(null);
  const [notice, setNotice] = useState('');
  const [actionError, setActionError] = useState('');
  const now = useCurrentTime();

  async function cancel(booking) {
    if (pendingId !== null || !canCancel(booking, Date.now())) return;
    if (!window.confirm(`Cancel your booking for ${booking.eventName}?`)) return;
    setPendingId(booking.id);
    setNotice('');
    setActionError('');
    try {
      await cancelBooking(booking.id, session.token);
      setNotice(`Booking cancelled for ${booking.eventName}.`);
      refresh();
    } catch (failure) {
      if (failure.status === 401) onSessionEnd(expiredSessionMessage);
      else {
        setActionError(failure.message);
        if (failure.status === 409) refresh();
      }
    } finally {
      setPendingId(null);
    }
  }

  return (
    <main>
      <div className="dashboard-hero"><div className="dashboard-width"><h1>My bookings</h1></div></div>
      <section className="dashboard-width dashboard-results" aria-label="Your booking history">
        {notice && <p className="message success-message mb-4" role="status">{notice}</p>}
        {actionError && <p className="message error-message mb-4" role="alert">{actionError}</p>}
        {loading && <p className="dashboard-state" role="status">Loading your bookings…</p>}
        {error && <div className="dashboard-state"><p role="alert">{error}</p>
          <button type="button" className="secondary-button mt-4" onClick={refresh}>Try again</button></div>}
        {!loading && !error && items.length === 0 && <p className="dashboard-state">You haven’t booked any tickets yet.</p>}
        {!loading && !error && items.length > 0 && (
          <ul className="record-list" role="list">
            {items.map((booking) => (
              <li className="record-card" key={booking.id}>
                <div>
                  <p className={`record-status ${booking.status === 'CANCELLED' ? 'record-cancelled' : ''}`}>
                    {booking.status === 'CANCELLED' ? 'Cancelled' : 'Confirmed'}
                  </p>
                  <h2>{booking.eventName}</h2>
                  <p>{formatSchedule(booking.eventDateTime)}</p>
                </div>
                <div className="record-actions">
                  <p><strong>{booking.tickets}</strong> {booking.tickets === 1 ? 'ticket' : 'tickets'} · <strong>{formatPrice(booking.totalPrice)}</strong> total</p>
                  <small>Booked {formatSchedule(booking.bookedAt)}</small>
                  {canCancel(booking, now) && (
                    <button type="button" className="secondary-button danger-button"
                      aria-label={`Cancel booking for ${booking.eventName}`}
                      disabled={pendingId !== null} onClick={() => cancel(booking)}>
                      {pendingId === booking.id ? 'Cancelling…' : 'Cancel booking'}
                    </button>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  );
}
