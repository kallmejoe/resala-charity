# Database Schema — `users` table (Auth)

**Status:** Implemented  
**Last verified:** Mon Dec 07 2026  
**Applies to:** `src/main/resources/schema.sql`, `src/main/java/com/resala/core/DatabaseManager.java`

---

## 1. New table: `users`

```sql
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY,
  username      TEXT    NOT NULL UNIQUE,
  email         TEXT    NOT NULL UNIQUE,
  password_hash TEXT    NOT NULL,
  role          TEXT    NOT NULL CHECK (role IN ('ADMIN','USER')),
  active        INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
  created_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### Column reference

| Column | Type | Constraint | Description |
|--------|------|------------|-------------|
| `id` | `INTEGER` | PRIMARY KEY | Auto-incremented surrogate key |
| `username` | `TEXT` | NOT NULL, UNIQUE | Login identifier |
| `email` | `TEXT` | NOT NULL, UNIQUE | User email address |
| `password_hash` | `TEXT` | NOT NULL | Hashed password (plaintext for demo — see risks) |
| `role` | `TEXT` | NOT NULL, CHECK (`ADMIN`,`USER`) | Role-based access control |
| `active` | `INTEGER` | NOT NULL DEFAULT 1, CHECK (0,1) | Soft-disable flag (1 = active) |
| `created_at` | `TEXT` | NOT NULL DEFAULT CURRENT_TIMESTAMP | ISO-8601 timestamp |

---

## 2. Seed data

A default admin account is inserted on first run so the app is usable immediately:

```sql
INSERT INTO users (username, email, password_hash, role, active)
SELECT 'admin', 'admin@resala.local', 'admin', 'ADMIN', 1
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');
```

The `seed_history` table pattern (already used for lookup data) guards against re-inserting on every startup.

### Default credentials (demo)

| Username | Password | Role |
|----------|----------|------|
| `admin` | `admin` | `ADMIN` |

> **Demo warning:** `password_hash` stores the literal string `admin` because password hashing is deferred. Replace `SimplePasswordHasher` with bcrypt/PBKDF2 before production.

---

## 3. Migration for existing databases

Existing `data/resala.db` files must gain the `users` table without data loss. Add to `DatabaseManager.migrate()`:

```java
Statement st = null;
try {
  st = connection.createStatement();
  st.execute("""
    CREATE TABLE IF NOT EXISTS users (
      id            INTEGER PRIMARY KEY,
      username      TEXT    NOT NULL UNIQUE,
      email         TEXT    NOT NULL UNIQUE,
      password_hash TEXT    NOT NULL,
      role          TEXT    NOT NULL CHECK (role IN ('ADMIN','USER')),
      active        INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
      created_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
    )
    """);
} catch (SQLException ignored) {
  // table already exists
} finally {
  try { if (st != null) st.close(); } catch (SQLException ignored) {}
}
```

Use `CREATE TABLE IF NOT EXISTS` (not `ALTER TABLE`) because the table may not exist at all in older databases.

---

## 4. Schema diff (before → after)

### Before (`schema.sql`, current)

Tables: `event_types`, `skills`, `need_types`, `donors`, `donations`, `events`, `volunteers`, `volunteer_skills`, `volunteer_hours`, `payment_methods`, `payments`, `event_registrations`, `beneficiaries`, `distributions`, `seed_history`.

### After (planned)

All of the above, plus: `users`.

No existing table is altered. No foreign keys reference `users` yet (stand-alone users; `Volunteer`/`Donor` linking is deferred).

---

## 5. Indexes (optional, future)

```sql
-- Already covered by UNIQUE constraints on username/email
-- CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
-- CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
-- CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);
```

SQLite `UNIQUE` constraints automatically create indexes, so no extra indexes are strictly required at this stage.

---

## 6. Related docs

- `docs/auth/auth-design.md` — full auth design (service API, roles, flows)
- `docs/auth/api.md` — `AuthService` / `SecurityContext` API reference
- `diagrams/merged/class-diagram.mermaid` — class diagram (must follow AGENTS.md diagram rule)
