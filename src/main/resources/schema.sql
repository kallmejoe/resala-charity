-- Resala Charity System, Phase 2 schema (matches docs/phase2/class-diagram-v2.drawio).
-- Money is stored in minor units (piastres) as INTEGER; the Java models use double pounds.
-- AUTOINCREMENT: an id is never given again after a delete (receipt numbers stay unique).

-- Accounts ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  username      TEXT    NOT NULL UNIQUE,
  email         TEXT    NOT NULL UNIQUE,
  password_hash TEXT    NOT NULL,
  role          TEXT    NOT NULL CHECK (role IN ('ADMIN','USER')),
  active        INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
  created_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Lookup tables (admin CRUD) ------------------------------------------------
CREATE TABLE IF NOT EXISTS event_types (
  id   INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS skills (
  id   INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS need_types (
  id   INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS audit_log (
  id      INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id INTEGER,
  action  TEXT NOT NULL,
  time    TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Donations and payments ----------------------------------------------------
CREATE TABLE IF NOT EXISTS donors (
  id      INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
  name    TEXT NOT NULL,
  email   TEXT,
  phone   TEXT
);
CREATE TABLE IF NOT EXISTS donations (
  id                INTEGER PRIMARY KEY AUTOINCREMENT,
  donor_id          INTEGER NOT NULL REFERENCES donors(id),
  donation_type     TEXT    NOT NULL CHECK (donation_type IN ('ONLINE','CHECK','IN_KIND')),
  amount_minor      INTEGER NOT NULL CHECK (amount_minor >= 0),
  donation_date     TEXT    NOT NULL,
  status            TEXT    NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PAID','CANCELLED')),
  campaign_event_id INTEGER REFERENCES events(id) ON DELETE SET NULL,
  transaction_ref   TEXT,
  check_number      TEXT,
  bank_name         TEXT,
  item_description  TEXT,
  quantity          INTEGER
);
CREATE TABLE IF NOT EXISTS payments (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  donation_id  INTEGER NOT NULL REFERENCES donations(id),
  amount_minor INTEGER NOT NULL CHECK (amount_minor > 0),
  fee_minor    INTEGER NOT NULL DEFAULT 0 CHECK (fee_minor >= 0),
  method_name  TEXT    NOT NULL,
  status       TEXT    NOT NULL CHECK (status IN ('PENDING','PAID','FAILED')),
  date         TEXT    NOT NULL
);

-- Communication -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS messages (
  id      INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id INTEGER NOT NULL,
  channel TEXT    NOT NULL,
  text    TEXT    NOT NULL,
  sent_at TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Events --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS events (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  title         TEXT    NOT NULL,
  event_type_id INTEGER REFERENCES event_types(id),
  date          TEXT    NOT NULL,
  location      TEXT,
  capacity      INTEGER NOT NULL CHECK (capacity > 0),
  status        TEXT    NOT NULL DEFAULT 'PLANNED' CHECK (status IN ('PLANNED','OPEN','ONGOING','COMPLETED'))
);
CREATE TABLE IF NOT EXISTS event_registrations (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  event_id    INTEGER NOT NULL REFERENCES events(id) ON DELETE CASCADE,
  user_id     INTEGER NOT NULL REFERENCES users(id),
  ticket_code TEXT    NOT NULL UNIQUE,
  attended    INTEGER NOT NULL DEFAULT 0 CHECK (attended IN (0,1)),
  UNIQUE (event_id, user_id)
);

-- Volunteers ----------------------------------------------------------------
CREATE TABLE IF NOT EXISTS volunteers (
  id        INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id   INTEGER REFERENCES users(id) ON DELETE SET NULL,
  name      TEXT    NOT NULL,
  phone     TEXT,
  available INTEGER NOT NULL DEFAULT 1 CHECK (available IN (0,1))
);
CREATE TABLE IF NOT EXISTS volunteer_skills (
  volunteer_id INTEGER NOT NULL REFERENCES volunteers(id) ON DELETE CASCADE,
  skill_id     INTEGER NOT NULL REFERENCES skills(id) ON DELETE CASCADE,
  PRIMARY KEY (volunteer_id, skill_id)
);
CREATE TABLE IF NOT EXISTS volunteer_preferences (
  volunteer_id  INTEGER NOT NULL REFERENCES volunteers(id) ON DELETE CASCADE,
  event_type_id INTEGER NOT NULL REFERENCES event_types(id) ON DELETE CASCADE,
  PRIMARY KEY (volunteer_id, event_type_id)
);
CREATE TABLE IF NOT EXISTS volunteer_assignments (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  volunteer_id INTEGER NOT NULL REFERENCES volunteers(id) ON DELETE CASCADE,
  event_id     INTEGER NOT NULL REFERENCES events(id) ON DELETE CASCADE,
  task         TEXT    NOT NULL,
  hours        INTEGER NOT NULL DEFAULT 0 CHECK (hours >= 0),
  UNIQUE (volunteer_id, event_id)
);

-- Beneficiaries -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS beneficiaries (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  name          TEXT    NOT NULL,
  family_size   INTEGER NOT NULL DEFAULT 1 CHECK (family_size > 0),
  need_type_id  INTEGER REFERENCES need_types(id),
  need_level    INTEGER NOT NULL DEFAULT 1 CHECK (need_level BETWEEN 1 AND 5),
  registered_on TEXT    NOT NULL
);
CREATE TABLE IF NOT EXISTS distributions (
  id             INTEGER PRIMARY KEY AUTOINCREMENT,
  beneficiary_id INTEGER NOT NULL REFERENCES beneficiaries(id) ON DELETE CASCADE,
  donation_id    INTEGER REFERENCES donations(id) ON DELETE SET NULL,
  item           TEXT    NOT NULL,
  quantity       INTEGER NOT NULL CHECK (quantity > 0),
  date           TEXT    NOT NULL
);
CREATE TABLE IF NOT EXISTS impact_notes (
  id      INTEGER PRIMARY KEY AUTOINCREMENT,
  program TEXT    NOT NULL,
  note    TEXT    NOT NULL,
  rating  INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
  date    TEXT    NOT NULL
);

-- Seed data (runs once) -----------------------------------------------------
CREATE TABLE IF NOT EXISTS seed_history (
  name   TEXT PRIMARY KEY,
  ran_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO event_types (name)
SELECT name FROM (SELECT 'Fundraiser' AS name UNION ALL SELECT 'Workshop' UNION ALL SELECT 'Outreach')
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'phase2_seed');

INSERT INTO skills (name)
SELECT name FROM (SELECT 'Packing' AS name UNION ALL SELECT 'Teaching' UNION ALL SELECT 'Medical Support')
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'phase2_seed');

INSERT INTO need_types (name)
SELECT name FROM (SELECT 'Food' AS name UNION ALL SELECT 'Clothing' UNION ALL SELECT 'Medical' UNION ALL SELECT 'Education')
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'phase2_seed');

INSERT INTO users (username, email, password_hash, role, active)
SELECT 'admin', 'admin@resala.local', '41f79cd75e083c4bc13074531144c373:5d268ab263a035652cc5aee62e653d493582e3abf7a9f4e2ec7e70a98e5444c6', 'ADMIN', 1
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'phase2_seed')
  AND NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');

INSERT INTO users (username, email, password_hash, role, active)
SELECT 'user', 'user@resala.local', 'fa3f97e8c917a33b101dade56a5f9383:df80ea43e8dd9cfd9e90245299dc320604c45602be25b9b0563f91ebbcf40076', 'USER', 1
WHERE NOT EXISTS (SELECT 1 FROM seed_history WHERE name = 'phase2_seed')
  AND NOT EXISTS (SELECT 1 FROM users WHERE username = 'user');

INSERT OR IGNORE INTO seed_history (name) VALUES ('phase2_seed');

CREATE INDEX IF NOT EXISTS idx_donations_donor ON donations(donor_id);
CREATE INDEX IF NOT EXISTS idx_registrations_user ON event_registrations(user_id);
CREATE INDEX IF NOT EXISTS idx_assignments_volunteer ON volunteer_assignments(volunteer_id);
CREATE INDEX IF NOT EXISTS idx_distributions_beneficiary ON distributions(beneficiary_id);
CREATE INDEX IF NOT EXISTS idx_messages_user ON messages(user_id);
