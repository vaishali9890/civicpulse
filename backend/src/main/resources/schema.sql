CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS users (
  id            BIGSERIAL PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  email         VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  role          VARCHAR(20)  NOT NULL
);

CREATE TABLE IF NOT EXISTS complaints (
  id            BIGSERIAL PRIMARY KEY,
  title         VARCHAR(150) NOT NULL,
  description   TEXT NOT NULL,
  category      VARCHAR(30)  NOT NULL DEFAULT 'UNCLASSIFIED',
  priority      VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM',
  status        VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
  lat           DOUBLE PRECISION NOT NULL,
  lng           DOUBLE PRECISION NOT NULL,
  geom          geography(Point,4326) GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(lng, lat),4326)::geography) STORED,
  reporter_id   BIGINT REFERENCES users(id),
  ai_category   VARCHAR(30),
  ai_priority   VARCHAR(10),
  ai_confidence DOUBLE PRECISION,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_complaints_geom ON complaints USING GIST (geom);
CREATE INDEX IF NOT EXISTS idx_complaints_status ON complaints (status);
CREATE INDEX IF NOT EXISTS idx_complaints_created ON complaints (created_at DESC);

CREATE TABLE IF NOT EXISTS audit_log (
  id           BIGSERIAL PRIMARY KEY,
  complaint_id BIGINT NOT NULL REFERENCES complaints(id),
  actor_id     BIGINT,
  action       VARCHAR(50) NOT NULL,
  detail       TEXT,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- v2: duplicate detection + photo
ALTER TABLE complaints ADD COLUMN IF NOT EXISTS duplicate_of BIGINT;
ALTER TABLE complaints ADD COLUMN IF NOT EXISTS photo_path VARCHAR(100);
