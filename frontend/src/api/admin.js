import { requestAuthenticated } from './authenticated.js';

export function listManagedEvents(token, signal) {
  return requestAuthenticated('/api/events/admin', token, { signal });
}

export function createEvent(event, token) {
  return requestAuthenticated('/api/events', token, { method: 'POST', body: event });
}

export function updateEvent(id, event, token) {
  return requestAuthenticated(`/api/events/${id}`, token, { method: 'PUT', body: event });
}

export function addEventSeats(id, seats, token) {
  return requestAuthenticated(`/api/events/${id}/add-seats`, token, { method: 'POST', body: { seats } });
}

export function deleteEvent(id, token) {
  return requestAuthenticated(`/api/events/${id}`, token, { method: 'DELETE' });
}
