import { useState } from 'react';
import { login, register } from './api/auth.js';
import { loadSession, saveSession } from './session.js';

export default function App() {
  const [session, setSession] = useState(loadSession);
  const [mode, setMode] = useState('login');
  const [email, setEmail] = useState('');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [pending, setPending] = useState(false);
  const registering = mode === 'register';

  function switchMode() {
    setMode(registering ? 'login' : 'register');
    setError('');
    setNotice('');
  }

  async function submit(event) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const credentials = { email: email.trim(), password: fields.get('password') };
    setError('');
    setNotice('');
    setPending(true);
    try {
      if (registering) {
        await register({ ...credentials, name: fields.get('name').trim() });
        setMode('login');
        setNotice('Account created. Sign in to continue.');
      } else {
        const result = await login(credentials);
        if (!result?.token) throw new Error('Sign-in returned no session. Try again.');
        const nextSession = { email: credentials.email, token: result.token };
        saveSession(nextSession);
        setSession(nextSession);
      }
    } catch (failure) {
      setError(failure.message);
    } finally {
      setPending(false);
    }
  }

  function signOut() {
    saveSession(null);
    setSession(null);
    setEmail('');
    setNotice('');
    setError('');
  }

  return (
    <main className="app-shell grid min-h-screen">
      <aside className="brand-panel flex flex-col justify-between">
        <div className="wordmark flex items-center gap-3">
          <span className="brand-mark" aria-hidden="true" />
          <span>Gatepass</span>
        </div>
        <div className="brand-message">
          <p>Your ticket<br />{' '}to <em>live events.</em></p>
        </div>
      </aside>

      <section className="account-panel grid place-items-center">
        <div className="account-content w-full">
          {session ? (
            <>
              <h1>You’re signed in</h1>
              <p className="intro">Signed in as <strong>{session.email}</strong>.</p>
              <button className="primary-button mt-8 w-full" type="button" onClick={signOut}>Sign out</button>
            </>
          ) : (
            <>
              <h1>{registering ? 'Create an account' : 'Sign in'}</h1>
              {notice && <p className="message success-message" role="status">{notice}</p>}
              {error && <p className="message error-message" role="alert">{error}</p>}
              <form key={mode} className="mt-8 grid gap-5" onSubmit={submit}>
                {registering && (
                  <label>
                    Full name
                    <input name="name" autoComplete="name" required placeholder="Your name" />
                  </label>
                )}
                <label>
                  Email address
                  <input name="email" type="email" autoComplete="email" required
                    placeholder="you@example.com" value={email} onChange={(event) => setEmail(event.target.value)} />
                </label>
                <label>
                  Password
                  <input name="password" type="password" required minLength={registering ? 8 : undefined}
                    autoComplete={registering ? 'new-password' : 'current-password'}
                    aria-describedby={registering ? 'password-hint' : undefined} />
                  {registering && <span className="field-hint" id="password-hint">At least 8 characters.</span>}
                </label>
                <button className="primary-button mt-2" type="submit" disabled={pending}>
                  {pending ? 'Please wait…' : registering ? 'Create account' : 'Sign in'}
                </button>
              </form>
              <p className="switch-mode mt-7">
                {registering ? 'Already have an account?' : 'New to Gatepass?'}{' '}
                <button type="button" onClick={switchMode} disabled={pending}>
                  {registering ? 'Sign in' : 'Create an account'}
                </button>
              </p>
            </>
          )}
        </div>
      </section>
    </main>
  );
}
