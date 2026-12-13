import { useState } from 'react';
import { addEventSeats, createEvent, deleteEvent, listManagedEvents, updateEvent } from './api/admin.js';
import { formatPrice, formatSchedule } from './format.js';
import { expiredSessionMessage, useRemoteList } from './useRemoteList.js';

function localDateTime(value) {
  if (!value) return '';
  const date = new Date(value);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

function EventEditor({ event, pending, onSave, onClose }) {
  const editing = Boolean(event.id);
  const originalLocalTime = localDateTime(event.dateTime);

  function submit(formEvent) {
    formEvent.preventDefault();
    const fields = new FormData(formEvent.currentTarget);
    const enteredTime = fields.get('dateTime');
    const dateTime = editing && enteredTime === originalLocalTime
      ? event.dateTime : new Date(enteredTime).toISOString();
    const details = {
      eventCode: fields.get('eventCode').trim(),
      name: fields.get('name').trim(),
      venue: fields.get('venue').trim(),
      category: fields.get('category').trim(),
      dateTime,
      ticketPrice: Number(fields.get('ticketPrice')),
    };
    if (!editing) details.seatsAvailable = Number(fields.get('seatsAvailable'));
    onSave(details, event.id);
  }

  return (
    <form className="event-search-form admin-editor" aria-label={editing ? 'Edit event' : 'Create event'}
      onSubmit={submit}>
      <h2>{editing ? `Edit ${event.name}` : 'Create an event'}</h2>
      <fieldset className="event-search-grid grid gap-4 mt-4" disabled={pending}>
        <label>Event code<input name="eventCode" required maxLength="255" defaultValue={event.eventCode} /></label>
        <label>Event name<input name="name" required maxLength="255" defaultValue={event.name} /></label>
        <label>Venue<input name="venue" required maxLength="255" defaultValue={event.venue} /></label>
        <label>Category<input name="category" required maxLength="255" defaultValue={event.category} /></label>
        <label>Start date and time
          <input name="dateTime" type="datetime-local" required defaultValue={originalLocalTime}
            aria-describedby="admin-date-hint" />
        </label>
        <label>Ticket price<input name="ticketPrice" type="number" min="0" max="9999999999.99"
          step="0.01" required defaultValue={event.ticketPrice} /></label>
        {!editing && <label>Available seats<input name="seatsAvailable" type="number" min="0"
          max="2147483647" step="1" required /></label>}
      </fieldset>
      <p className="field-hint mt-2" id="admin-date-hint">Enter the start time in your local time zone.</p>
      <div className="event-search-actions mt-4 flex flex-wrap gap-3">
        <button className="primary-button" type="submit" disabled={pending}>
          {pending ? 'Saving…' : editing ? 'Save changes' : 'Create event'}
        </button>
        <button className="secondary-button" type="button" disabled={pending} onClick={onClose}>Close</button>
      </div>
    </form>
  );
}

export default function AdminEvents({ session, onSessionEnd }) {
  const { items, loading, error, refresh } = useRemoteList(listManagedEvents, session.token, onSessionEnd);
  const [editor, setEditor] = useState(null);
  const [seatEvent, setSeatEvent] = useState(null);
  const [pending, setPending] = useState(false);
  const [notice, setNotice] = useState('');
  const [actionError, setActionError] = useState('');

  function chooseEditor(event) {
    setNotice('');
    setActionError('');
    setSeatEvent(null);
    setEditor(event);
  }

  function chooseSeats(event) {
    setNotice('');
    setActionError('');
    setEditor(null);
    setSeatEvent(event);
  }

  async function change(action, successMessage) {
    if (pending) return;
    setPending(true);
    setActionError('');
    setNotice('');
    try {
      await action();
      setNotice(successMessage);
      setEditor(null);
      setSeatEvent(null);
      refresh();
    } catch (failure) {
      if (failure.status === 401) onSessionEnd(expiredSessionMessage);
      else setActionError(failure.message);
    } finally {
      setPending(false);
    }
  }

  function save(details, id) {
    if (id) return change(() => updateEvent(id, details, session.token), `${details.name} updated.`);
    return change(() => createEvent(details, session.token), `${details.name} created.`);
  }

  function addSeats(event) {
    event.preventDefault();
    const seats = Number(new FormData(event.currentTarget).get('seats'));
    return change(() => addEventSeats(seatEvent.id, seats, session.token), `Seats added to ${seatEvent.name}.`);
  }

  function remove(event) {
    if (window.confirm(`Delete ${event.name}?`)) {
      change(() => deleteEvent(event.id, session.token), `${event.name} deleted.`);
    }
  }

  return (
    <main>
      <div className="dashboard-hero"><div className="dashboard-width"><h1>Manage events</h1></div></div>
      <section className="dashboard-width dashboard-results" aria-label="Event administration">
        <button className="primary-button" type="button" disabled={pending}
          onClick={() => chooseEditor({})}>New event</button>
        {notice && <p className="message success-message" role="status">{notice}</p>}
        {actionError && <p className="message error-message" role="alert">{actionError}</p>}
        {editor && <EventEditor key={editor.id ?? 'new'} event={editor} pending={pending}
          onSave={save} onClose={() => chooseEditor(null)} />}
        {seatEvent && (
          <form className="event-search-form admin-editor" aria-label="Add seats" onSubmit={addSeats}>
            <h2>Add seats to {seatEvent.name}</h2>
            <label className="mt-4 ticket-quantity">Seats to add
              <input name="seats" type="number" min="1" max="2147483647" step="1" required disabled={pending} />
            </label>
            <div className="event-search-actions mt-4 flex flex-wrap gap-3">
              <button className="primary-button" type="submit" disabled={pending}>
                {pending ? 'Saving…' : 'Add seats'}
              </button>
              <button className="secondary-button" type="button" disabled={pending}
                onClick={() => chooseSeats(null)}>Close</button>
            </div>
          </form>
        )}
        {loading && <p className="dashboard-state mt-4" role="status">Loading events…</p>}
        {error && <div className="dashboard-state mt-4"><p role="alert">{error}</p>
          <button type="button" className="secondary-button mt-4" onClick={refresh}>Try again</button></div>}
        {!loading && !error && items.length === 0 && <p className="dashboard-state mt-4">No events yet.</p>}
        {!loading && !error && items.length > 0 && (
          <ul className="record-list mt-4" role="list">
            {items.map((event) => (
              <li className="record-card" key={event.id}>
                <div>
                  <p className="record-status">{event.eventCode}</p>
                  <h2>{event.name}</h2>
                  <p>{event.venue} · {formatSchedule(event.dateTime)}</p>
                  <p>{formatPrice(event.ticketPrice)} · {event.seatsAvailable.toLocaleString()} seats available</p>
                </div>
                <div className="record-actions record-toolbar">
                  <button className="secondary-button" type="button" aria-label={`Edit ${event.name}`} disabled={pending}
                    onClick={() => chooseEditor(event)}>Edit</button>
                  <button className="secondary-button" type="button" aria-label={`Add seats to ${event.name}`} disabled={pending}
                    onClick={() => chooseSeats(event)}>Add seats</button>
                  <button className="secondary-button danger-button" type="button" aria-label={`Delete ${event.name}`} disabled={pending}
                    onClick={() => remove(event)}>Delete</button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  );
}
