# Resala Charity System

Java app for managing donations, volunteers, events, and beneficiaries.

## Requirements

- JDK 17+
- Maven 3.9+

## Compile & Run

```bash
mvn compile
mvn -q exec:java
mvn javafx:run
```

The SQLite database is created at `data/resala.db` on first run. Delete it to reset.
Schema: `src/main/resources/schema.sql` (it also inserts the sample lookup data).

## Authentication & Authorization

Login, registration, and roles (`ADMIN` / `USER`) are implemented in `src/main/java/com/resala/auth/`. All access is gated behind a login prompt.

### Default credentials (demo)

| Username | Password | Role |
|----------|----------|------|
| `admin` | `admin` | `ADMIN` |

> Password hashing is deferred for this demo; credentials are stored as plaintext. Replace `SimplePasswordHasher` before production.

### Run

```bash
# Console app (includes login gate + role-based menu)
mvn -q exec:java

# Admin JavaFX UI (separate launcher)
mvn javafx:run -DmainClass=com.resala.gui.AdminGuiMain

# User JavaFX UI (separate launcher)
mvn javafx:run -DmainClass=com.resala.gui.UserGuiMain
```

See `docs/auth/` for the full design, schema, and API reference.

