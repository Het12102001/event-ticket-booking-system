import { useEffect, useState } from 'react';

export const expiredSessionMessage = 'Your session expired. Please sign in again.';

export function useRemoteList(load, token, onSessionEnd) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    load(token, controller.signal).then((data) => {
      if (controller.signal.aborted) return;
      if (!Array.isArray(data)) throw new Error('The server returned an unexpected response.');
      setItems(data);
      setLoading(false);
    }).catch((failure) => {
      if (controller.signal.aborted) return;
      if (failure.status === 401) {
        onSessionEnd(expiredSessionMessage);
        return;
      }
      setError(failure.message);
      setLoading(false);
    });
    return () => controller.abort();
  }, [attempt, load, token, onSessionEnd]);

  function refresh() {
    setError('');
    setLoading(true);
    setAttempt((previous) => previous + 1);
  }

  return { items, loading, error, refresh };
}
