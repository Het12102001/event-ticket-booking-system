const loadError = 'Could not load events. Try again in a moment.';

async function fetchEvents(path, token, signal) {
  let response;
  try {
    response = await fetch(path, {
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

export function listEvents(token, signal) {
  return fetchEvents('/api/events', token, signal);
}

export function searchEvents(token, filters, signal) {
  const query = new URLSearchParams(filters).toString();
  return query ? fetchEvents(`/api/events/search?${query}`, token, signal) : listEvents(token, signal);
}
