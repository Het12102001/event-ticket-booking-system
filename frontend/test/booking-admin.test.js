import assert from 'node:assert/strict';
import { test } from 'node:test';
import { bookTickets, cancelBooking, listBookings } from '../src/api/bookings.js';
import { addEventSeats, createEvent, deleteEvent, listManagedEvents, updateEvent } from '../src/api/admin.js';
import { canBook, canCancel, ticketQuantity } from '../src/bookingRules.js';

test('booking requests use the authenticated user and server booking endpoints', async (t) => {
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json({ id: 7 }));
  await bookTickets(3, 2, 'token');
  await listBookings('token');
  await cancelBooking(7, 'token');
  assert.deepEqual(fetch.mock.calls.map(({ arguments: [path, options] }) => [
    path, options.method, options.headers.Authorization, options.body && JSON.parse(options.body),
  ]), [
    ['/api/events/3/book', 'POST', 'Bearer token', { tickets: 2 }],
    ['/api/bookings/me', 'GET', 'Bearer token', undefined],
    ['/api/bookings/7/cancel', 'POST', 'Bearer token', undefined],
  ]);
});

test('admin requests use the management routes and accept a bodyless delete', async (t) => {
  const event = { name: 'Jazz Night' };
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json({ id: 4 }));
  fetch.mock.mockImplementationOnce(async () => new Response(null, { status: 204 }), 4);
  await listManagedEvents('token');
  await createEvent(event, 'token');
  await updateEvent(4, event, 'token');
  await addEventSeats(4, 10, 'token');
  assert.equal(await deleteEvent(4, 'token'), null);
  assert.deepEqual(fetch.mock.calls.map(({ arguments: [path, options] }) => [
    path, options.method, options.headers.Authorization, options.body && JSON.parse(options.body),
  ]), [
    ['/api/events/admin', 'GET', 'Bearer token', undefined],
    ['/api/events', 'POST', 'Bearer token', event],
    ['/api/events/4', 'PUT', 'Bearer token', event],
    ['/api/events/4/add-seats', 'POST', 'Bearer token', { seats: 10 }],
    ['/api/events/4', 'DELETE', 'Bearer token', undefined],
  ]);
});

test('booking and admin errors preserve the backend reason and status', async (t) => {
  t.mock.method(globalThis, 'fetch', async () =>
    Response.json({ message: 'Not enough seats available' }, { status: 409 }));
  await assert.rejects(bookTickets(3, 2, 'token'), {
    status: 409, message: 'Not enough seats available',
  });
});

test('booking is disabled for sold-out or started events', () => {
  const now = Date.parse('2035-06-14T18:00:00Z');
  assert.equal(canBook({ dateTime: '2035-06-14T18:00:01Z', seatsAvailable: 2 }, now), true);
  assert.equal(canBook({ dateTime: '2035-06-14T18:00:00Z', seatsAvailable: 2 }, now), false);
  assert.equal(canBook({ dateTime: '2035-06-14T18:00:01Z', seatsAvailable: 0 }, now), false);
  assert.equal(ticketQuantity('2', 2), 2);
  for (const value of ['', '0', '-1', '1.5', '3']) {
    assert.throws(() => ticketQuantity(value, 2), /whole number/i);
  }
});

test('only confirmed bookings for events in the future can be cancelled', () => {
  const now = Date.parse('2035-06-14T18:00:00Z');
  const future = { status: 'CONFIRMED', eventDateTime: '2035-06-14T18:00:01Z' };
  assert.equal(canCancel(future, now), true);
  assert.equal(canCancel({ ...future, status: 'CANCELLED' }, now), false);
  assert.equal(canCancel({ ...future, eventDateTime: '2035-06-14T18:00:00Z' }, now), false);
});
