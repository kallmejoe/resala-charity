# Database Singleton Class Diagram

**Pattern:** Singleton (`DatabaseManager` + `ConfigManager`)  
**Location:** `com.resala.core`  
**Database:** SQLite at `data/resala.db`, schema in `src/main/resources/schema.sql`  
**Diagrams rendered:** Mermaid class diagram (GitHub / VS Code / Markdown viewers)

---

## Overview

`DatabaseManager` is the single point that opens and owns the application's SQLite `Connection`. It is a lazily-initialized, thread-safe singleton:

- Private constructor reads `db.url` from `ConfigManager`, creates the parent directory, opens the connection, enables `PRAGMA foreign_keys = ON`, runs `schema.sql`, then applies additive migrations.
- `getInstance()` is `synchronized` and creates the instance on first call.
- `getConnection()` returns the one shared `Connection` that every service receives.
- `close()` shuts the connection down; only the composition roots (`Main`, `GuiMain`) call it at shutdown.

Per the layering rule (`view → controller → service → DatabaseManager`), **only `DatabaseManager` opens a connection**. Services never call `DriverManager.getConnection`; they receive a `Connection` from the composition root and depend on `java.sql.Connection`, not on `DatabaseManager` itself.

---

## Class diagram

```mermaid
classDiagram
    direction LR

    class DatabaseManager {
        <<singleton>>
        -static DatabaseManager instance
        -final Connection connection
        -DatabaseManager()
        +static synchronized getInstance() DatabaseManager
        +getConnection() Connection
        +close() void
        -runScript(String) void
        -migrate(Connection) void
    }

    class ConfigManager {
        <<singleton>>
        -static ConfigManager instance
        -Properties props
        -ConfigManager()
        +static synchronized getInstance() ConfigManager
        +get(String) String
    }

    class Connection <<external>> {
        +prepareStatement(String) PreparedStatement
        +createStatement() Statement
        +setAutoCommit(boolean) void
        +commit() void
        +rollback() void
        +close() void
    }

    class DonationService {
        -Connection conn
    }
    class PaymentService {
        -Connection conn
    }
    class TransactionManager {
        -Connection connection
    }
    class EventService {
        -Connection conn
    }
    class EventTypeService {
        -Connection conn
    }
    class VolunteerService {
        -Connection conn
    }
    class BeneficiaryService {
        -Connection conn
    }
    class EventNotificationObserver {
        -Connection conn
    }

    DatabaseManager --> ConfigManager : reads db.url
    DatabaseManager --> Connection : owns single connection
    DonationService --> Connection : uses
    PaymentService --> Connection : uses
    TransactionManager --> Connection : uses
    EventService --> Connection : uses
    EventTypeService --> Connection : uses
    VolunteerService --> Connection : uses
    BeneficiaryService --> Connection : uses
    EventNotificationObserver --> Connection : uses
```

---

## What is connected to `DatabaseManager`

### Directly connected (compile/runtime references)

| Connected element | Relationship | Why |
|---|---|---|
| `ConfigManager` | `DatabaseManager --> ConfigManager` | `DatabaseManager` reads `db.url` via `ConfigManager.getInstance().get("db.url")` to build the JDBC URL. |
| `Connection` (`java.sql.Connection`) | `DatabaseManager --> Connection` | `DatabaseManager` owns the single shared connection, exposes it via `getConnection()`, and closes it via `close()`. |
| `schema.sql` (resource) | implicit dependency | Loaded from the classpath and executed at startup; additive migrations run afterwards. |

### Indirectly connected (receive the `Connection` from `DatabaseManager`)

These classes do **not** reference `DatabaseManager`; they depend on the `Connection` instance handed out by it:

| Consumer | Package | Connection field |
|---|---|---|
| `DonationService` | `donation/` | `conn` |
| `PaymentService` | `payment/` | `conn` |
| `TransactionManager` | `core/` | `connection` |
| `EventService` | `event/` | `conn` |
| `EventTypeService` | `event/` | `conn` |
| `VolunteerService` | `volunteer/` | `conn` |
| `BeneficiaryService` | `beneficiary/` | `conn` |
| `EventNotificationObserver` | `notification/` | `conn` |

The composition roots (`Main` for console, `GuiMain` for JavaFX) call `DatabaseManager.getInstance()`, obtain the `Connection`, pass it into the services above, and call `database.close()` on shutdown. They are entry points and are intentionally not drawn as nodes per the diagram rules.

---

## Design notes

- **Lazy + synchronized:** `instance` is created on first `getInstance()` call; the method is `synchronized` so only one instance exists even under concurrent access.
- **Single shared connection:** All services share the one `Connection` held by `DatabaseManager`. SQLite serializes writes, so this is sufficient for the single-process desktop app.
- **Foreign keys:** `PRAGMA foreign_keys = ON` is executed for the connection in the constructor, because SQLite foreign keys are per-connection.
- **Startup sequence:** open connection → enable foreign keys → run `schema.sql` → run additive migrations (`migrate`).
- **Shutdown:** `close()` is called exactly once at application exit by `Main` / `GuiMain`. After close, services must not use the connection.
- **No interface-only nodes:** `ConfigManager` and `DatabaseManager` are singletons, not interfaces; they appear because they are concrete runtime classes with real relationships. `Connection` is shown as `<<external>>` (JDK type) purely to expose what the singleton owns and hands out.
- **Diagram rule:** JavaFX/console entry points (`Main`, `GuiMain`) are omitted; they are composition roots, not design relationships.

---

## See also

- `src/main/java/com/resala/core/DatabaseManager.java` — the singleton implementation
- `src/main/java/com/resala/core/ConfigManager.java` — supplies `db.url`
- `src/main/resources/schema.sql` — SQLite schema executed at startup
- `docs/diagram.md` — full module-by-module class design (Module 0A covers `DatabaseManager` in context)
- `diagrams/merged/class-diagram.mermaid` — merged class diagram to keep in sync
- `AGENTS.md` — diagram rules and docs-in-sync requirement
