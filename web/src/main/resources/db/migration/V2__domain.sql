-- Arbeidsplassar, arbeidarar, beaconar, mottakarar og registreringar (kom/dro).

CREATE TABLE worksite (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(200) NOT NULL,
    address    VARCHAR(300),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    ended_at   TIMESTAMPTZ,                       -- styrer sletting etter 6 månader
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Kva formann har tilgang til kva arbeidsplass.
CREATE TABLE worksite_foreman (
    worksite_id BIGINT NOT NULL REFERENCES worksite (id) ON DELETE CASCADE,
    user_id     BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    PRIMARY KEY (worksite_id, user_id)
);

CREATE TABLE worker (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(200) NOT NULL,
    company    VARCHAR(200),
    phone      VARCHAR(40),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE beacon (
    id           BIGSERIAL PRIMARY KEY,
    major        INTEGER     NOT NULL CHECK (major BETWEEN 0 AND 65535),
    minor        INTEGER     NOT NULL UNIQUE CHECK (minor BETWEEN 0 AND 65535),
    label        VARCHAR(100),
    battery_pct  INTEGER,
    last_seen_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Kven som har kva beacon, med periode. Historikken stemmer sjølv om beaconen får ny eigar.
CREATE TABLE beacon_assignment (
    id         BIGSERIAL PRIMARY KEY,
    beacon_id  BIGINT      NOT NULL REFERENCES beacon (id) ON DELETE CASCADE,
    worker_id  BIGINT      NOT NULL REFERENCES worker (id) ON DELETE CASCADE,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to   TIMESTAMPTZ
);
CREATE UNIQUE INDEX beacon_assignment_one_open ON beacon_assignment (beacon_id) WHERE valid_to IS NULL;

-- ESP32-mottakarar. Berre SHA-256-hashen av nøkkelen blir lagra.
CREATE TABLE receiver (
    id            BIGSERIAL PRIMARY KEY,
    worksite_id   BIGINT       NOT NULL REFERENCES worksite (id) ON DELETE CASCADE,
    name          VARCHAR(100) NOT NULL,
    key_hash      VARCHAR(64) UNIQUE,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    min_rssi      INTEGER      NOT NULL DEFAULT -100,
    last_heard_at TIMESTAMPTZ,
    last_seq      BIGINT,
    battery_pct   INTEGER,
    battery_mv    INTEGER,
    power         VARCHAR(10) CHECK (power IN ('MAINS', 'BATTERY')),
    lte_rssi      INTEGER,
    firmware      VARCHAR(40),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Eitt besøk = éin "kom" og éin "dro". left_at er tom så lenge personen er på plassen.
CREATE TABLE visit (
    id           BIGSERIAL PRIMARY KEY,
    worksite_id  BIGINT      NOT NULL REFERENCES worksite (id) ON DELETE CASCADE,
    worker_id    BIGINT      NOT NULL REFERENCES worker (id) ON DELETE CASCADE,
    beacon_id    BIGINT      REFERENCES beacon (id) ON DELETE SET NULL,
    arrived_at   TIMESTAMPTZ NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    left_at      TIMESTAMPTZ
);
CREATE UNIQUE INDEX visit_one_open ON visit (worksite_id, worker_id) WHERE left_at IS NULL;
CREATE INDEX visit_site_arrived ON visit (worksite_id, arrived_at);
CREATE INDEX visit_worker ON visit (worker_id);
