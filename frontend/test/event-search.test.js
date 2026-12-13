import assert from 'node:assert/strict';
import { test } from 'node:test';
import { searchEvents } from '../src/api/events.js';
import { prepareEventFilters } from '../src/eventFilters.js';

test('prepares only supported, non-empty filters and keeps a zero price', () => {
  assert.deepEqual(prepareEventFilters({
    name: '  Jazz & Blues  ',
    venue: ' ',
    category: 'Concert',
    minPrice: '0',
    unrelated: 'ignored',
  }), { name: 'Jazz & Blues', category: 'Concert', minPrice: '0' });
});

test('rejects negative prices and reversed price and date ranges', () => {
  assert.throws(() => prepareEventFilters({ minPrice: '-1' }), /at least zero/i);
  assert.throws(() => prepareEventFilters({ maxPrice: '-1' }), /at least zero/i);
  assert.throws(() => prepareEventFilters({ minPrice: '30', maxPrice: '10' }), /minimum price/i);
  assert.throws(() => prepareEventFilters({
    startDate: '2035-06-15', endDate: '2035-06-14',
  }), /start date/i);
});

test('accepts equal dates and price boundaries', () => {
  const filters = { startDate: '2035-06-14', endDate: '2035-06-14', minPrice: '0', maxPrice: '0.00' };
  assert.deepEqual(prepareEventFilters(filters), filters);
});

test('sends filter values together in an authenticated and cancellable request', async (t) => {
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json([]));
  const { signal } = new AbortController();
  const filters = { name: 'Jazz & Blues', venue: 'City Hall', category: 'concert',
    startDate: '2035-06-14', endDate: '2035-06-16', minPrice: '0', maxPrice: '50' };

  assert.deepEqual(await searchEvents('session-token', filters, signal), []);
  const [path, options] = fetch.mock.calls[0].arguments;
  const url = new URL(path, 'http://localhost');
  assert.equal(url.pathname, '/api/events/search');
  assert.deepEqual(Object.fromEntries(url.searchParams), filters);
  assert.equal(options.method, 'GET');
  assert.equal(options.headers.Authorization, 'Bearer session-token');
  assert.equal(options.signal, signal);
});

test('uses the upcoming list when every filter is blank', async (t) => {
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json([]));
  await searchEvents('session-token', prepareEventFilters({ name: ' ' }));
  assert.equal(fetch.mock.calls[0].arguments[0], '/api/events');
});
