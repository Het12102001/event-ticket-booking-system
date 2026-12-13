export async function requestAuthenticated(path, token, { method = 'GET', body, signal } = {}) {
  const headers = { Authorization: `Bearer ${token}` };
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  let response;
  try {
    response = await fetch(path, { method, headers, signal, body: JSON.stringify(body) });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new Error('Could not reach the server. Try again in a moment.');
  }

  if (response.status === 204) return null;
  const payload = await response.json().catch(() => null);
  if (!response.ok) {
    const fallback = {
      400: 'Check your entries and try again.',
      403: 'You don’t have permission to do that.',
      404: 'This item is no longer available.',
    }[response.status];
    const error = new Error(payload?.message || fallback || 'The request failed. Try again in a moment.');
    error.status = response.status;
    throw error;
  }
  return payload;
}
