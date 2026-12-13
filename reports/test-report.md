# Gatepass test report

## Automated results

| Check | Result |
| --- | --- |
| Spring Boot suite with Docker PostgreSQL | 96 passed, 0 failed |
| Frontend Node test suite | 19 passed, 0 failed |
| Vite production build | Passed |

The backend suite covers registration and JWT access, event validation and filtering, administrator permissions, booking and cancellation rules, and concurrent changes to seat inventory. The frontend suite covers request parameters and payloads, error responses, search ranges, and when booking and cancellation controls should be available.

## Browser verification

Headless Chrome used the production frontend build, a local Spring Boot instance, and a disposable PostgreSQL database. The checks covered:

- Registration, sign-in, invalid credential feedback, and sign-out.
- Upcoming events ordered by date, sold-out controls, and mobile layout.
- Combined search filters, inclusive UTC dates, free-event filtering, empty results, and clearing filters.
- Ticket booking and the updated seat count, followed by cancellation and restored inventory.
- Booking history, including the original total and cancelled status.
- Admin-only navigation, listing past and upcoming events, creating and editing an event, adding seats, and deleting an event without bookings.

The [screenshots](../screenshots/) use disposable test accounts and events.
