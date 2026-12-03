# Deployment notes

> These steps were written but **not tested** end-to-end. Expect to adjust details for your provider.

## Option A – one server (simplest, everything already works)
Any small VPS (2 GB RAM or more) with Docker installed.

1. Copy the project to the server and edit `docker-compose.yml`:
   - `frontend.build.args.VITE_API_URL` → `http://<server-ip>:8080` (or your https API domain)
   - `backend.environment.CORS_ORIGINS` → the URL where the frontend is served (e.g. `http://<server-ip>:3000`)
   - `JWT_SECRET` → a long random value (do not keep the default)
2. `docker compose up -d --build`
3. Open ports 3000 and 8080 in the firewall.
4. For HTTPS, put a reverse proxy (Caddy or Nginx) in front and use real domains.
   Browsers block an https frontend (Vercel) from calling an http API, so use https for both.

## Option B – Vercel frontend + hosted backend
- **Frontend (Vercel):** import the repo, set Root Directory to `frontend`, add env var `VITE_API_URL=https://<your-api>`.
- **Backend + AI service:** any Docker host (Render, Railway, Fly.io). Vercel cannot run Spring Boot.
- **PostgreSQL with PostGIS:** a managed provider that supports the PostGIS extension (for example Neon or Supabase).
- **Redis:** a managed Redis (for example Upstash).
- **Kafka:** a managed Kafka (for example Confluent Cloud or Upstash Kafka). Managed Kafka needs SASL/SSL settings,
  so you must add the provider's `spring.kafka.properties.*` values to the backend and similar settings to the
  Python service. This is the hardest part of Option B.
- Uploaded photos are stored on local disk (`UPLOAD_DIR`). On hosts with ephemeral disks they disappear on redeploy:
  attach a persistent volume or move uploads to S3/Cloudinary.

## Environment variables (backend)
| Name | Purpose |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | PostgreSQL connection |
| `REDIS_HOST` | Redis host |
| `KAFKA_BOOTSTRAP` | Kafka bootstrap servers |
| `JWT_SECRET` | At least 32 characters |
| `CORS_ORIGINS` | Comma-separated frontend URLs |
| `UPLOAD_DIR` | Where photos are stored |
| `SENTRY_DSN` | Optional. Empty = Sentry disabled |

## Sentry
Create a project at sentry.io, copy the DSN and set `SENTRY_DSN` for the backend.
Frontend Sentry (`@sentry/react`) is not added yet.
