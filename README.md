# CivicPulse – Smart City Issue Detection & Resolution Platform

Citizens report civic issues (potholes, garbage, broken streetlights, leaks) on a map. An AI service suggests a
category and priority. **Authorized staff make the final decision.** Everyone sees updates live.

## Architecture

```mermaid
flowchart LR
  UI[React + Leaflet] -- REST / JWT --> API[Spring Boot]
  UI <-- WebSocket STOMP --> API
  API --> PG[(PostgreSQL + PostGIS)]
  API <--> R[(Redis cache)]
  API -- complaint.created --> K{{Kafka}}
  K --> AI[FastAPI + scikit-learn]
  AI -- complaint.classified --> K
  K -- retry + DLT --> API
```

**Design rules**
- PostgreSQL is the permanent source of truth (every change also lands in `audit_log`).
- Redis is a disposable cache (stats, 30s TTL). If Redis is down the API still works.
- Kafka carries async events. The consumer retries 3 times, then sends the message to `complaint.classified.DLT`.
- AI only writes `ai_category` / `ai_priority`. Only an ADMIN can set the real `category` / `priority`
  (`PATCH /api/complaints/{id}/decision`).

## Run everything

```bash
docker compose up --build
```

| Service | URL |
|---|---|
| Frontend | http://localhost:3000 |
| API + Swagger | http://localhost:8080/swagger-ui.html |
| AI service | http://localhost:8000/docs |

Demo accounts: `admin@civicpulse.dev / admin123`, `worker@civicpulse.dev / worker123`.
Public sign-up creates CITIZEN accounts.

Local frontend dev: `cd frontend && npm install && npm run dev` (http://localhost:5173).

## Features
- Map-based reporting with optional photo (JPEG/PNG/WebP, max 5 MB)
- Real-time updates (WebSocket) and live dashboard counters (Redis-cached)
- AI suggestion of category/priority; admin approval required
- Duplicate detection: open complaint within 100 m + similar text is flagged
- Role-based access (Citizen, Worker, Admin), audit log of every change
- Login/register rate limiting (Redis), optional Sentry error tracking

## Roles

| Role | Can do |
|---|---|
| Anyone | Browse map, list, stats |
| CITIZEN | Report issues |
| WORKER | Change complaint status |
| ADMIN | Approve AI suggestions, set category/priority/status |

## API

| Method | Path | Auth |
|---|---|---|
| POST | /api/auth/register, /api/auth/login | public |
| GET | /api/complaints, /api/complaints/{id}, /api/complaints/stats | public |
| GET | /api/complaints/nearby?lat&lng&radius(m) | public (PostGIS ST_DWithin) |
| POST | /api/complaints | logged in |
| POST | /api/complaints/{id}/photo (multipart `file`) | reporter, WORKER, ADMIN |
| PATCH | /api/complaints/{id}/status | WORKER, ADMIN |
| PATCH | /api/complaints/{id}/decision | ADMIN |
| WS | /ws, topic `/topic/complaints` | public |

## Tests and load

```bash
cd backend && mvn test
k6 run load-test/k6-complaints.js
```

## Deployment notes
- Frontend: Vercel (set `VITE_API_URL` to the backend URL).
- Backend + AI service: Render / Railway / Fly.io / any Docker host. Vercel cannot run Spring Boot.
- Set `JWT_SECRET`, `DB_URL`, `REDIS_HOST`, `KAFKA_BOOTSTRAP`, `CORS_ORIGINS` as environment variables.

## More docs
- `docs/INTERVIEW.md` – pitch, design decisions, likely questions, resume bullets, demo script
- `docs/DEPLOYMENT.md` – deployment options and environment variables

## Roadmap (next steps)
1. Move photo storage to S3 / Cloudinary
2. Better duplicate detection with embeddings
3. Integration tests with Testcontainers (Postgres+PostGIS, Kafka)
4. Sentry in the frontend, transactional outbox for Kafka publishing
5. Better ML: train on real complaint data, evaluate with precision/recall
