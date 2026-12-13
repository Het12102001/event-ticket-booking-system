async function submitCredentials(path, credentials) {
  let response;
  try {
    response = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(credentials),
    });
  } catch {
    throw new Error('Could not reach the server. Try again in a moment.');
  }

  const payload = await response.json().catch(() => null);
  if (!response.ok) {
    const fallback = response.status === 400
      ? 'Check your entries and try again.'
      : 'Something went wrong. Try again in a moment.';
    throw new Error(payload?.message || fallback);
  }
  return payload;
}

export function login(credentials) {
  return submitCredentials('/api/auth/login', credentials);
}

export function register(account) {
  return submitCredentials('/api/auth/register', account);
}
