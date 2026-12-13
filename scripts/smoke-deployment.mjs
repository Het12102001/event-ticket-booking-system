import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { setTimeout as delay } from 'node:timers/promises';

const endpoint = process.argv[2];
assert.ok(endpoint, 'Pass the local deployment URL as the first argument.');
const base = new URL(endpoint);

function request(path, options = {}) {
  return fetch(new URL(path, base), { signal: AbortSignal.timeout(5000), ...options });
}

async function waitForReadiness() {
  const deadline = Date.now() + 120_000;
  while (Date.now() < deadline) {
    const response = await request('/actuator/health/readiness').catch(() => null);
    if (response?.ok && (await response.json()).status === 'UP') return;
    await delay(1000);
  }
  throw new Error('The app and its database did not become ready within two minutes.');
}

function post(path, body) {
  return request(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

await waitForReadiness();

const home = await request('/');
assert.equal(home.status, 200, 'React document must be public');
const html = await home.text();
assert.match(html, /<title>Gatepass<\/title>/);
const assets = [...html.matchAll(/(?:src|href)="([^"]*\/assets\/[^"]+)"/g)].map((match) => match[1]);
assert.equal(assets.length, 2, 'Production document must reference the JavaScript and CSS bundles');
for (const asset of assets) {
  const response = await request(asset);
  assert.equal(response.status, 200, 'Production assets must be public');
  assert.match(response.headers.get('content-type'), /javascript|text\/css/i);
}

assert.equal((await request('/api/events')).status, 401, 'Events must still require authentication');

const credentials = { email: `ci-${randomUUID()}@example.test`, password: 'LocalSmokePassword123' };
const register = await post('/api/auth/register', { ...credentials, name: 'Deployment Smoke User' });
assert.equal(register.status, 201, 'Registration must write to PostgreSQL');

const login = await post('/api/auth/login', credentials);
assert.equal(login.status, 200, 'The registered user must be able to sign in');
const { token } = await login.json();
assert.ok(token, 'Login must return a token');

const events = await request('/api/events', { headers: { Authorization: `Bearer ${token}` } });
assert.equal(events.status, 200);
assert.ok(Array.isArray(await events.json()), 'The authenticated events endpoint must return an array');

console.log('Deployment smoke test passed: PostgreSQL readiness, React assets, registration, sign-in, and protected API.');
