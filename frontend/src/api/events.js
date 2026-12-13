const loadError = 'Could not load events. Try again in a moment.';

export async function listEvents(token, signal) {
  let response;
  try {
    response = await fetch('/api/events', {
      method: 'GET',
      headers: { Authorization: `Bearer ${token}` },
      signal,
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new Error(loadError);
  }

  if (!response.ok) {
    const error = new Error(loadError);
    error.status = response.status;
    throw error;
  }

  const events = await response.json().catch(() => null);
  if (!Array.isArray(events)) throw new Error(loadError);
  return events;
}
