import assert from 'node:assert/strict';
import { test } from 'node:test';
import { login, register } from '../src/api/auth.js';

function mockFetch(t, response) {
  return t.mock.method(globalThis, 'fetch', async () => response);
}

test('login posts credentials and returns the token issued by the backend', async (t) => {
  const fetch = mockFetch(t, Response.json({ token: 'issued-token' }));
  const credentials = { email: 'user@example.com', password: 'Password123' };

  assert.deepEqual(await login(credentials), { token: 'issued-token' });
  const [url, options] = fetch.mock.calls[0].arguments;
  assert.equal(url, '/api/auth/login');
  assert.equal(options.method, 'POST');
  assert.equal(options.headers['Content-Type'], 'application/json');
  assert.deepEqual(JSON.parse(options.body), credentials);
});

test('registration posts the name and credentials and returns the created user', async (t) => {
  const account = { name: 'Test User', email: 'user@example.com', password: 'Password123' };
  const user = { id: 1, name: account.name, email: account.email, role: 'USER' };
  const fetch = mockFetch(t, Response.json(user, { status: 201 }));

  assert.deepEqual(await register(account), user);
  const [url, options] = fetch.mock.calls[0].arguments;
  assert.equal(url, '/api/auth/register');
  assert.equal(options.method, 'POST');
  assert.deepEqual(JSON.parse(options.body), account);
});

test('a rejected sign-in surfaces the backend message', async (t) => {
  mockFetch(t, Response.json({ message: 'Invalid credentials' }, { status: 401 }));

  await assert.rejects(login({ email: 'user@example.com', password: 'wrong' }), {
    message: 'Invalid credentials',
  });
});

test('an unstructured backend error is readable', async (t) => {
  mockFetch(t, new Response('Bad request', { status: 400 }));
  await assert.rejects(register({}), { message: 'Check your entries and try again.' });
});

test('a connection error explains how to retry', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => {
    throw new TypeError('Failed to fetch');
  });
  await assert.rejects(login({}), { message: 'Could not reach the server. Try again in a moment.' });
});
