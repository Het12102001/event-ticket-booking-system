import assert from 'node:assert/strict';
import { test } from 'node:test';
import { listEvents } from '../src/api/events.js';

test('loads upcoming events with the current bearer token', async (t) => {
  const events = [{ id: 7, name: 'Jazz Night', seatsAvailable: 14 }];
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json(events));
  const { signal } = new AbortController();

  assert.deepEqual(await listEvents('session-token', signal), events);
  const [url, options] = fetch.mock.calls[0].arguments;
  assert.equal(url, '/api/events');
  assert.equal(options.method, 'GET');
  assert.equal(options.headers.Authorization, 'Bearer session-token');
  assert.equal(options.signal, signal);
});

test('keeps an empty event list as a successful response', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => Response.json([]));
  assert.deepEqual(await listEvents('session-token'), []);
});

test('reports unauthorized sessions and server errors separately', async (t) => {
  const fetch = t.mock.method(globalThis, 'fetch', async () =>
    new Response(null, { status: 401 }));
  fetch.mock.mockImplementationOnce(async () => new Response(null, { status: 503 }), 1);

  await assert.rejects(listEvents('expired-token'), { status: 401 });
  await assert.rejects(listEvents('session-token'), {
    status: 503,
    message: 'Could not load events. Try again in a moment.',
  });
});

test('preserves cancellation for an event request that was aborted', async (t) => {
  const aborted = new DOMException('Aborted', 'AbortError');
  t.mock.method(globalThis, 'fetch', async () => { throw aborted; });
  await assert.rejects(listEvents('session-token'), { name: 'AbortError' });
});
