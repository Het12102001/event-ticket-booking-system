# Gatepass

Gatepass is an event ticket booking system with a React and Tailwind frontend, a Spring Boot REST API, and PostgreSQL. Customers can register, sign in, search upcoming events, book tickets, and cancel eligible bookings. Admins can create, edit, and delete events and add seats.

## Run locally

You’ll need Java 21, Docker with Compose, and Node.js 22.12 or later. In `backend`, copy `.env.example` to `.env` and fill in local database credentials and a base64-encoded JWT signing key of at least 32 bytes.

```powershell
cd backend
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
# Edit .env before starting the services.
docker compose up -d postgres
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC'
```

In a second terminal, from the repository root:

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

Open the URL printed by Vite. The development proxy sends `/api` to Spring Boot on port 8080. Set `BACKEND_ORIGIN` before starting Vite if the backend uses another port. See the [frontend setup](frontend/README.md) for build instructions.

### Local admin account

Registration creates a regular user. To try the admin screens with your local database, register a test account, then open PostgreSQL from the `backend` directory:

```powershell
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'your-test-account@example.com';
```

Sign out and sign back in to see **Admin events**.

## Screenshots

| Sign in | Upcoming events |
| --- | --- |
| ![Sign-in screen](screenshots/sign-in.png) | ![Event search and booking cards](screenshots/upcoming-events.png) |

| My bookings | Admin events |
| --- | --- |
| ![Booking history and cancellation](screenshots/my-bookings.png) | ![Event management and seat controls](screenshots/admin-events.png) |

## Tests

Run `.\mvnw.cmd test` from `backend` with Docker running. From `frontend`, run `npm.cmd test` and `npm.cmd run build`. The [test report](reports/test-report.md) records the final results and browser coverage.

## CI/CD

GitHub Actions checks both applications and tests the deployment image. See [CI/CD and Render setup](reports/ci-cd.md) for the first deployment and how later commits deploy automatically.

## My AI Usage

ChatGPT helped plan the implementation and work through the assessment requirements. OpenAI Codex inspected the local repository, wrote tests and application code in small steps, ran the suites, debugged failures, and exercised the application in a browser. AI-assisted commits include a co-author trailer.

The workflow used observed failing tests to define each change before implementation. Database integration tests and browser checks caught issues that a code review alone would have missed, including seat inventory under concurrent requests and a local PostgreSQL time zone mismatch. Original AI session records belong in [prompts/](prompts/).
