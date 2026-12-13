# Gatepass frontend

Use Node.js 22.12 or later. Start PostgreSQL and the Spring Boot backend first. On Windows, run these commands from `backend` after configuring `.env` from `.env.example`.

```powershell
docker compose up -d postgres
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC'
```

Then, from `frontend`:

```powershell
npm.cmd ci
npm.cmd run dev
```

Open the local URL printed by Vite. The dev server proxies `/api` to `http://127.0.0.1:8080`. Set `BACKEND_ORIGIN` before starting Vite if the backend runs on another port. For production, serve the built frontend and `/api` on the same origin.

Run `npm.cmd test` for the frontend tests and `npm.cmd run build` to create `dist/`.
