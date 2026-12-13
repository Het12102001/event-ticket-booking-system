# Gatepass CI/CD

## GitHub checks

[Gatepass CI](../.github/workflows/backend-ci.yml) runs on pull requests to `main` and pushes to `main`. It tests and packages Spring Boot with PostgreSQL Testcontainers, runs frontend tests and builds React, and then builds and starts the same Docker image Render will use. The smoke test checks database readiness, serves the compiled frontend, and exercises registration, sign-in, and an authenticated API request. GitHub saves the backend JUnit results as an artifact.

## First Render deployment

1. In the [Render dashboard](https://dashboard.render.com/), select **New → Blueprint**. Connect the GitHub account that owns the repository, select `event-ticket-booking-system`, and choose its `main` branch.
2. Review and apply [`render.yaml`](../render.yaml). It creates one Docker web service and a PostgreSQL 17 database in Singapore. Render generates the JWT signing key and supplies the private database credentials. External database access is disabled by default.
3. Once Render reports a successful deploy, open its `onrender.com` URL and try registration and sign-in. The web service uses `/actuator/health/readiness` to check that Spring Boot can serve traffic and reach PostgreSQL.

After setup, Render deploys new commits from `main` only after GitHub checks pass. This uses Render's GitHub integration and requires no deploy hook or Render API key in GitHub.

The Blueprint uses free plans for a demo. Free web services can spin down when idle, and Free Render Postgres expires after 30 days. Review [Render's free plan limits](https://render.com/docs/free) before using the deployment for anything that needs persistent availability.

## Create an admin on Render

Wait until the release that includes admin setup is **Live**. In Render, open the **Gatepass web service** and select **Environment**. Add these variables together:

| Key | Value |
| --- | --- |
| `GATEPASS_BOOTSTRAP_ADMIN_EMAIL` | An email you control that has never been registered in Gatepass |
| `GATEPASS_BOOTSTRAP_ADMIN_PASSWORD` | A unique password with at least 16 characters and at most 72 UTF-8 bytes |

Select **Save and deploy**. On startup, Gatepass creates the account as `ADMIN` using its private PostgreSQL connection. It skips existing email addresses, so regular accounts keep their roles and passwords.

Sign in with the new account and confirm that **Admin events** appears. Then remove both variables and choose **Save and deploy** again. The account remains in PostgreSQL. Keep the password in Render and your password manager.

## Run the deployment check locally

From the repository root with Docker Desktop and Node.js running:

```powershell
docker compose -f compose.smoke.yml up -d --build
$address = docker compose -f compose.smoke.yml port app 8080
node scripts/smoke-deployment.mjs "http://$address"
docker compose -f compose.smoke.yml down --volumes
```

The smoke stack uses a temporary PostgreSQL service and separate test credentials.
