CREATE TABLE IF NOT EXISTS event_types (
  id INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS skills (
  id INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS need_types (
  id INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS donors (
  id INTEGER PRIMARY KEY,
  name TEXT NOT NULL,
  type TEXT NOT NULL,
  email TEXT,
  phone TEXT,
  active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS donations (
  id INTEGER PRIMARY KEY,
  donor_id INTEGER NOT NULL REFERENCES donors(id),
  donation_type TEXT NOT NULL CHECK (donation_type IN ('ONLINE','CHECK','IN_KIND')),
  amount_minor INTEGER NOT NULL,
  item_description TEXT,
  quantity INTEGER,
  estimated_value_minor INTEGER,
  reference_number TEXT,
  donation_date TEXT NOT NULL,
  notes TEXT,
  status TEXT NOT NULL DEFAULT 'COMPLETED' CHECK (status IN ('PENDING','COMPLETED','CANCELLED','REFUNDED','FAILED'))
);
CREATE TABLE IF NOT EXISTS events (
  id            INTEGER PRIMARY KEY,
  title         TEXT    NOT NULL,
  event_type_id INTEGER NOT NULL REFERENCES event_types(id),
  date          TEXT    NOT NULL,
  capacity      INTEGER NOT NULL CHECK (capacity > 0),
  hours         INTEGER NOT NULL DEFAULT 0 CHECK (hours >= 0),
  status        TEXT    NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','OPEN','CLOSED')),
  description   TEXT
);
CREATE TABLE IF NOT EXISTS volunteers (
  id        INTEGER PRIMARY KEY,
  name      TEXT    NOT NULL,
  email     TEXT,
  phone     TEXT,
  available INTEGER NOT NULL DEFAULT 1 CHECK (available IN (0, 1))
);

CREATE TABLE IF NOT EXISTS volunteer_skills (
  volunteer_id INTEGER NOT NULL REFERENCES volunteers(id) ON DELETE CASCADE,
  skill_id     INTEGER NOT NULL REFERENCES skills(id),
  PRIMARY KEY (volunteer_id, skill_id)
);
CREATE TABLE IF NOT EXISTS volunteer_hours (
  id           INTEGER PRIMARY KEY,
  volunteer_id INTEGER NOT NULL REFERENCES volunteers(id) ON DELETE CASCADE,
  event_id     INTEGER NOT NULL REFERENCES events(id) ON DELETE CASCADE,
  skill_id     INTEGER NOT NULL REFERENCES skills(id),
  work_date    TEXT    NOT NULL,
  hours        REAL    NOT NULL DEFAULT 0 CHECK (hours >= 0),
  logged_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (volunteer_id, event_id)
);

CREATE TABLE IF NOT EXISTS payment_methods (
  id INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS payments (
  id INTEGER PRIMARY KEY,
  payer_type TEXT NOT NULL,
  payer_id INTEGER NOT NULL,
  amount_minor INTEGER NOT NULL CHECK (amount_minor > 0),
  fee_minor INTEGER NOT NULL DEFAULT 0 CHECK (fee_minor >= 0),
  currency TEXT NOT NULL DEFAULT 'EGP' CHECK (currency = 'EGP'),
  payment_method_id INTEGER NOT NULL REFERENCES payment_methods(id),
  status TEXT NOT NULL CHECK (status IN ('PENDING','PAID','FAILED')),
  idempotency_key TEXT NOT NULL UNIQUE,
  failure_code TEXT,
  failure_message TEXT,
  notes TEXT,
  reference_type TEXT,
  reference_id INTEGER,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  paid_at TEXT,
  CHECK (status <> 'PAID' OR (reference_type IS NOT NULL AND reference_id IS NOT NULL AND paid_at IS NOT NULL)),
  CHECK (status <> 'FAILED' OR failure_code IS NOT NULL),
  CHECK (status = 'FAILED' OR failure_code IS NULL)
);

CREATE TABLE IF NOT EXISTS event_registrations (
  id             INTEGER PRIMARY KEY,
  event_id       INTEGER NOT NULL REFERENCES events(id),
  attendee_name  TEXT    NOT NULL,
  attendee_email TEXT,
  ticket_ref     TEXT    NOT NULL UNIQUE,
  checked_in     INTEGER NOT NULL DEFAULT 0 CHECK (checked_in IN (0,1)),
  volunteer_id   INTEGER REFERENCES volunteers(id) ON DELETE SET NULL,
  skill_id       INTEGER REFERENCES skills(id)
);
CREATE TABLE IF NOT EXISTS beneficiaries (
  id             INTEGER PRIMARY KEY,
  name           TEXT NOT NULL,
  phone          TEXT,
  household_size INTEGER NOT NULL DEFAULT 1 CHECK (household_size > 0),
  need_type_id   INTEGER NOT NULL REFERENCES need_types(id),
  status         TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'CLOSED')),
  notes          TEXT,
  impact_score   INTEGER DEFAULT 0 CHECK (impact_score >= 0 AND impact_score <= 10)
);

CREATE TABLE IF NOT EXISTS distributions (
  id                INTEGER PRIMARY KEY,
  beneficiary_id    INTEGER NOT NULL REFERENCES beneficiaries(id),
  donation_id       INTEGER REFERENCES donations(id),
  item_description  TEXT NOT NULL,
  quantity          INTEGER NOT NULL CHECK (quantity > 0),
  distribution_date TEXT NOT NULL,
  notes             TEXT
);
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY,
  username      TEXT    NOT NULL UNIQUE,
  email         TEXT    NOT NULL UNIQUE,
  password_hash TEXT    NOT NULL,
  role          TEXT    NOT NULL CHECK (role IN ('ADMIN','USER')),
  active        INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
  created_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS seed_history (
  name TEXT PRIMARY KEY,
  ran_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
BEGIN TRANSACTION;

INSERT INTO event_types (name)
SELECT name FROM (
  SELECT 'Fundraiser' AS name
  UNION ALL SELECT 'Workshop'
  UNION ALL SELECT 'Volunteer Drive'
)
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'lookup_init');

INSERT INTO skills (name)
SELECT name FROM (
  SELECT 'Packing' AS name
  UNION ALL SELECT 'Teaching'
  UNION ALL SELECT 'Medical Support'
)
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'lookup_init');

INSERT INTO need_types (name)
SELECT name FROM (
  SELECT 'Food' AS name
  UNION ALL SELECT 'Clothing'
  UNION ALL SELECT 'Medical'
  UNION ALL SELECT 'Education'
)
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'lookup_init');

INSERT INTO payment_methods (name)
SELECT name FROM (
  SELECT 'CASH' AS name
  UNION ALL SELECT 'CARD'
  UNION ALL SELECT 'WALLET'
)
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'payment_methods_init');

INSERT INTO users (username, email, password_hash, role, active)
SELECT 'admin', 'admin@resala.local', 'admin', 'ADMIN', 1
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'auth_init')
  AND NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');

INSERT OR IGNORE INTO seed_history (name) VALUES ('lookup_init');
INSERT OR IGNORE INTO seed_history (name) VALUES ('payment_methods_init');
INSERT OR IGNORE INTO seed_history (name) VALUES ('auth_init');

COMMIT;

CREATE INDEX IF NOT EXISTS idx_payments_payer_created
  ON payments(payer_type, payer_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_payments_status_created
ON payments(status, created_at);

CREATE INDEX IF NOT EXISTS idx_volunteer_skills_skill
  ON volunteer_skills(skill_id);

CREATE INDEX IF NOT EXISTS idx_volunteer_hours_volunteer
  ON volunteer_hours(volunteer_id, work_date DESC);

CREATE INDEX IF NOT EXISTS idx_volunteer_hours_event
  ON volunteer_hours(event_id);

CREATE INDEX IF NOT EXISTS idx_donations_donor ON donations(donor_id);
CREATE INDEX IF NOT EXISTS idx_donations_date ON donations(donation_date DESC);
