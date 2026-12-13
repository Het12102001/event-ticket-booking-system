const storageKey = 'gatepass.session';

export function loadSession() {
  try {
    const session = JSON.parse(sessionStorage.getItem(storageKey));
    return session?.token && session?.email ? session : null;
  } catch {
    return null;
  }
}

export function saveSession(session) {
  try {
    if (session) {
      sessionStorage.setItem(storageKey, JSON.stringify(session));
    } else {
      sessionStorage.removeItem(storageKey);
    }
  } catch {
    // The in-memory session still works if the browser blocks storage.
  }
}
