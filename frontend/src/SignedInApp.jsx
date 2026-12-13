import { useState } from 'react';
import AdminEvents from './AdminEvents.jsx';
import EventsDashboard from './EventsDashboard.jsx';
import MyBookings from './MyBookings.jsx';

export default function SignedInApp({ session, onSessionEnd }) {
  const [page, setPage] = useState('events');
  const isAdmin = session.role === 'ADMIN';
  const navigation = [
    ['events', 'Events'],
    ['bookings', 'My bookings'],
    ...(isAdmin ? [['admin', 'Admin events']] : []),
  ];
  const pageProps = { session, onSessionEnd };

  return (
    <div className="dashboard min-h-screen">
      <header className="dashboard-header">
        <div className="dashboard-width shell-header">
          <div className="wordmark flex items-center gap-3">
            <span className="brand-mark" aria-hidden="true" /> Gatepass
          </div>
          <nav className="main-nav" aria-label="Main">
            {navigation.map(([id, label]) => (
              <button type="button" key={id} aria-current={page === id ? 'page' : undefined}
                onClick={() => setPage(id)}>{label}</button>
            ))}
          </nav>
          <div className="dashboard-account flex flex-wrap items-center gap-3">
            <span>{session.email}</span>
            <button className="secondary-button" type="button" onClick={() => onSessionEnd()}>Sign out</button>
          </div>
        </div>
      </header>
      {page === 'bookings' ? <MyBookings {...pageProps} />
        : page === 'admin' && isAdmin ? <AdminEvents {...pageProps} />
          : <EventsDashboard {...pageProps} />}
    </div>
  );
}
