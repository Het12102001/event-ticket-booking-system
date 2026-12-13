import { requestAuthenticated } from './authenticated.js';

export function bookTickets(eventId, tickets, token) {
  return requestAuthenticated(`/api/events/${eventId}/book`, token, { method: 'POST', body: { tickets } });
}

export function listBookings(token, signal) {
  return requestAuthenticated('/api/bookings/me', token, { signal });
}

export function cancelBooking(id, token) {
  return requestAuthenticated(`/api/bookings/${id}/cancel`, token, { method: 'POST' });
}
