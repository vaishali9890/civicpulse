# CivicPulse – Interview Guide

## 30-second pitch
CivicPulse lets citizens report civic problems (potholes, garbage, broken streetlights) on a map.
An AI service suggests a category and priority, but **only authorized staff make the final decision**.
Updates reach every open browser in real time. The system is event-driven (Kafka), keeps PostgreSQL/PostGIS as the
single source of truth, and uses Redis only for disposable data (cache, rate limits).

## Architecture in one breath
React + Leaflet → REST/JWT → Spring Boot → PostgreSQL+PostGIS.
After a complaint is saved, Spring Boot publishes `complaint.created` to Kafka. A FastAPI service consumes it,
classifies the text (TF-IDF + Logistic Regression) and publishes `complaint.classified`. Spring Boot consumes that,
stores the AI *suggestion* in separate columns, and pushes the update to browsers over WebSocket (STOMP).

## Design decisions (and the "why" interviewers ask)

**Why PostgreSQL as source of truth?** Complaints, users and the audit log need ACID guarantees and relational integrity.
Everything else can be rebuilt from it.

**Why PostGIS?** Radius search (`ST_DWithin`) on a `geography` column with a GiST index is much faster and more correct
than computing distances in application code. It also powers duplicate detection (same area, similar text).

**Why Redis?** Two disposable uses: a 30-second cache for dashboard stats (cache-aside) and per-IP rate limiting on
login/register. If Redis is down, the API still works (it falls back to the database / skips limiting).

**Why Kafka and not a plain REST call to the AI service?** The AI call is slow and can fail. With Kafka the user gets an
instant response, the AI service can be down or scaled independently, failed messages are retried (3×, 1 s apart) and then
moved to a dead-letter topic instead of blocking the queue. Be ready to say: for a small app a simple queue would also
work; Kafka was chosen to learn and demonstrate event-driven design.

**Why does AI only "suggest"?** Wrong automated decisions in a public service have real consequences. AI writes
`ai_category`/`ai_priority`; only an ADMIN can set the real `category`/`priority` (`PATCH /decision`). Every action is
written to `audit_log`.

**Why JWT?** Stateless auth, easy to scale horizontally. Roles (CITIZEN, WORKER, ADMIN) are enforced with
`@PreAuthorize`. Public sign-up can only create CITIZEN accounts.

**How does duplicate detection work?** On create, find open complaints within 100 m (PostGIS) and compare text with
Jaccard word overlap. If similarity ≥ 0.30 the new complaint is flagged `duplicate_of`. It is only a flag: an admin
decides whether to close it.

**How are uploads handled safely?** Only JPEG/PNG/WebP, max 5 MB, random UUID file names (no path traversal, no
overwrite), only the reporter or staff may upload.

## Known limitations (say these yourself – it shows maturity)
1. **Dual write:** the DB save and the Kafka publish are not atomic. Production fix: transactional outbox pattern.
2. **ML is a baseline:** trained on a tiny hand-written dataset. Next step: real labelled data, evaluation with
   precision/recall, embeddings for better duplicate detection.
3. **Uploads on local disk:** fine for one server; production would use S3/Cloudinary.
4. **Tests:** unit tests exist (JWT, text similarity). Integration tests with Testcontainers are the next step.
5. **WebSocket topic is public** (read-only complaint feed). Private per-user topics would need STOMP authentication.
6. **Single Kafka partition / broker:** fine for a demo, not for scale.

## Likely questions
- What happens if the AI service is down? → Complaints are still saved; Kafka keeps the messages; they are processed
  when the service returns.
- What if a message keeps failing? → Retried 3 times, then goes to `complaint.classified.DLT`.
- How would you scale it? → Stateless Spring Boot behind a load balancer, more Kafka partitions + consumer group
  members, read replicas for Postgres, Redis cache.
- How do you prevent two admins overwriting each other? → Not handled yet; add optimistic locking (`@Version`).
- Biggest bug you hit? → Pick a real one, e.g. Spring Security returning 403 for every error because `/error` was not
  permitted, hiding the real message.

## Resume bullets (replace the [..] with your real numbers after running k6)
- Built CivicPulse, a full-stack smart-city issue platform (React, TypeScript, Spring Boot, PostgreSQL/PostGIS, Redis,
  Kafka, FastAPI) with role-based JWT security and real-time WebSocket updates.
- Designed an event-driven pipeline: Kafka topics with retry and dead-letter handling connect Spring Boot to a Python
  ML service that suggests complaint category and priority; a human-in-the-loop admin workflow makes final decisions.
- Implemented geospatial search and duplicate detection using PostGIS `ST_DWithin` with GiST indexing.
- Added Redis cache-aside caching and per-IP rate limiting; load-tested with k6 ([X] req/s, p95 [Y] ms).
- Containerized all services with Docker Compose and set up GitHub Actions CI (build + unit tests).

## 5-minute demo script
1. Open the map, sign in as a citizen, click the map, report "Deep pothole near bus stop" with a photo.
2. Open a second window as admin: the report appears **without refresh**.
3. Wait 2–3 seconds: "AI suggestion: pothole, high priority" appears. Click **Approve**.
4. Report a similar complaint nearby: show the **possible duplicate** badge.
5. Show Swagger (`/swagger-ui.html`) and explain the Kafka flow with the diagram in the README.
