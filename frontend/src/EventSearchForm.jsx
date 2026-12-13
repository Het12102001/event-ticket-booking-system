import { useState } from 'react';
import { prepareEventFilters } from './eventFilters.js';

export default function EventSearchForm({ onSearch }) {
  const [error, setError] = useState('');

  function submit(event) {
    event.preventDefault();
    try {
      const filters = prepareEventFilters(Object.fromEntries(new FormData(event.currentTarget)));
      setError('');
      onSearch(filters);
    } catch (failure) {
      setError(failure.message);
    }
  }

  function clear(event) {
    event.currentTarget.form.reset();
    setError('');
    onSearch({});
  }

  return (
    <form className="event-search-form" aria-label="Search events" onSubmit={submit}>
      <div className="event-search-grid grid gap-4">
        <label className="event-search-name">
          Event name
          <input name="name" type="search" placeholder="Search by name" />
        </label>
        <label>
          Venue
          <input name="venue" placeholder="Any venue" />
        </label>
        <label>
          Category
          <input name="category" placeholder="Any category" />
        </label>
        <label>
          Start date
          <input name="startDate" type="date" aria-describedby="event-date-hint" />
        </label>
        <label>
          End date
          <input name="endDate" type="date" aria-describedby="event-date-hint" />
        </label>
        <label>
          Minimum price
          <input name="minPrice" type="number" min="0" step="any" placeholder="No minimum" />
        </label>
        <label>
          Maximum price
          <input name="maxPrice" type="number" min="0" step="any" placeholder="No maximum" />
        </label>
      </div>
      <p className="field-hint mt-2" id="event-date-hint">Date filters include the full day in UTC.</p>
      {error && <p className="message error-message" role="alert">{error}</p>}
      <div className="event-search-actions mt-4 flex flex-wrap gap-3">
        <button className="primary-button" type="submit">Search events</button>
        <button className="secondary-button" type="button" onClick={clear}>Clear filters</button>
      </div>
    </form>
  );
}
