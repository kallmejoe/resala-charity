# Authentication & Authorization Design — Resala Charity System

**Status:** Implemented  
**Last verified:** Mon Dec 07 2026  
**Applies to:** `src/main/java/com/resala/auth/` (new package)

---

## 1. Overview

The Resala Charity System currently has **no user authentication or authorization**. Anyone who launches the app gets full access to all modules (donations, events, beneficiaries, volunteers, payments).

This document specifies a **login, registration, and roles** feature with:

- **One shared backend** (`com.resala.auth`) used by all UIs.
- **Two entirely separate JavaFX UIs:** an **Admin UI** and a **User UI**, each with its own launcher entry point.
- **A console entry point** (`Main.java`) for testing without the GUI.
- **Two roles:** `ADMIN` and `USER`.

### Goals

| Goal | How it's achieved |
|------|-------------------|
| Gate all access behind login | Login prompt before any module or dashboard is shown |
| Separate admin and user experiences | Two distinct JavaFX launchers + role-based dashboards |
| Keep the backend shared | Single `AuthService` + `SecurityContext` used by console and both GUIs |
| Minimal new dependencies | No Spring Security / JWT; plain JDBC + optional built-in hashing |
| Stand-alone users at start | `User` is not yet linked to `Volunteer` / `Donor`; linking is deferred |

### Non-goals (deferred)

- Password hashing with bcrypt/PBKDF2 (plaintext acceptable for this demo)
- Linking `User` to `Volunteer` / `Donor` records
- OAuth / social login
- "Remember me" / persistent sessions across restarts

---

## 2. Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                      CONSOLE (Main.java)                    │
│  login/register → role-based menu → module controllers      │
└─────────────────────────────────────────────────────────────┘
                              ▲
                              │ uses AuthService / SecurityContext
┌─────────────────────────────────────────────────────────────┐
│                    JAVAFX ADMIN UI (AdminGuiMain)           │
│  AdminLoginView → AdminDashboard → full module access       │
└─────────────────────────────────────────────────────────────┘
                              ▲
                              │ uses AuthService / SecurityContext
┌─────────────────────────────────────────────────────────────┐
│                    JAVAFX USER UI (UserGuiMain)             │
│  UserLoginView → UserDashboard → limited module access      │
└─────────────────────────────────────────────────────────────┘
                              ▲
                              │ uses AuthService / SecurityContext
┌─────────────────────────────────────────────────────────────┐
│                    SHARED BACKEND (com.resala.auth)         │
│  AuthService · SecurityContext · User · Role · PasswordHasher│
└─────────────────────────────────────────────────────────────┘
                              ▲
                              │ JDBC
┌─────────────────────────────────────────────────────────────┐
│                    SQLite (data/resala.db)                  │
│  users table (+ migration for existing databases)           │
└─────────────────────────────────────────────────────────────┘
```

### Package layout

```
src/main/java/com/resala/auth/
├── Role.java              # enum: ADMIN, USER
├── User.java              # stand-alone user model
├── PasswordHasher.java    # interface: hash / verify
├── SimplePasswordHasher.java  # demo implementation (pluggable)
├── AuthError.java         # error codes
├── AuthException.java     # checked/unchecked auth exception
├── AuthService.java       # login / register / changePassword / logout
├── SecurityContext.java   # current-user session holder
└── module-info / package private helpers
```

### Key design decisions

1. **`SecurityContext` is a singleton holder of the current `User`.** Controllers call `SecurityContext.getInstance().getCurrentUser()` and `hasRole(Role.ADMIN)` to enforce authorization. There is no per-request JWT or Spring Security context.
2. **Roles are checked at the controller/service layer**, not scattered in views. Views call controllers; controllers enforce role rules.
3. **`User` is stand-alone.** It has no foreign key to `Volunteer` or `Donor`. Linking is a future enhancement.
4. **Two separate JavaFX launchers.** `AdminGuiMain` and `UserGuiMain` are independent entry points. Each shows its own login view, then its own dashboard. There is no single `AppShell` that switches roles after login (per user decision).

---

## 3. Data model

### `User` (stand-alone)

| Field | Type | Constraints | Notes |
|-------|------|-------------|-------|
| `id` | `long` | PK, autoincrement | |
| `username` | `String` | NOT NULL, UNIQUE | Login identifier |
| `email` | `String` | NOT NULL, UNIQUE | |
| `passwordHash` | `String` | NOT NULL | Hashed (or plaintext for demo) |
| `role` | `String` (`ADMIN` \| `USER`) | NOT NULL, CHECK | Role-based access |
| `active` | `int` | NOT NULL DEFAULT 1, CHECK (0,1) | Soft disable |
| `createdAt` | `String` (ISO-8601) | NOT NULL DEFAULT CURRENT_TIMESTAMP | |

### `Role` enum

```java
public enum Role {
    ADMIN,   // full access to all modules
    USER     // limited: view events, register, donate, own profile
}
```

---

## 4. Database schema

### New table (`users`)

Add to `src/main/resources/schema.sql`:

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

### Seed data (default admin)

Insert a default `admin` / `admin` account on first run, guarded by `seed_history` (same pattern as existing lookup data):

```sql
INSERT INTO users (username, email, password_hash, role, active)
SELECT 'admin', 'admin@resala.local', 'admin', 'ADMIN', 1
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');
```

> **Demo note:** The password is stored as the literal string `admin` because password hashing is deferred for this demo. Replace `SimplePasswordHasher` with bcrypt/PBKDF2 before production.

### Migration for existing databases

Add to `DatabaseManager.migrate()`:

```java
st.execute("CREATE TABLE IF NOT EXISTS users (...)");
```

This ensures existing `data/resala.db` files get the `users` table on next startup without losing data.

---

## 5. Auth service API

### `AuthService`

| Method | Signature | Description |
|--------|-----------|-------------|
| `login` | `User login(String username, String password)` | Returns `User` on success; throws `AuthException` on invalid credentials or inactive account |
| `register` | `User register(String username, String email, String password, Role role)` | Creates a new user; throws if username/email taken |
| `changePassword` | `void changePassword(long userId, String oldPassword, String newPassword)` | |
| `logout` | `void logout()` | Clears `SecurityContext` |
| `findByUsername` | `Optional<User> findByUsername(String username)` | |
| `isAuthenticated` | `boolean isAuthenticated()` | Delegates to `SecurityContext` |

### `SecurityContext`

| Method | Signature | Description |
|--------|-----------|-------------|
| `getInstance` | `static SecurityContext getInstance()` | Singleton |
| `getCurrentUser` | `User getCurrentUser()` | Returns logged-in `User` or `null` |
| `setCurrentUser` | `void setCurrentUser(User user)` | Called by `AuthService` after login |
| `clear` | `void clear()` | Called on logout |
| `hasRole` | `boolean hasRole(Role role)` | `true` if current user has the given role |
| `isAdmin` | `boolean isAdmin()` | Shortcut for `hasRole(Role.ADMIN)` |
| `isUser` | `boolean isUser()` | Shortcut for `hasRole(Role.USER)` |
| `isAuthenticated` | `boolean isAuthenticated()` | `true` if `getCurrentUser() != null` |

### `AuthError` codes

| Code | Meaning |
|------|---------|
| `INVALID_CREDENTIALS` | Wrong username or password |
| `USERNAME_TAKEN` | Registration username already exists |
| `EMAIL_TAKEN` | Registration email already exists |
| `ACCOUNT_INACTIVE` | User account is disabled |
| `USER_NOT_FOUND` | Username does not exist |

---

## 6. Role-based access control matrix

| Action | ADMIN | USER |
|--------|-------|------|
| Login / register | ✅ | ✅ |
| View own profile | ✅ | ✅ |
| Change own password | ✅ | ✅ |
| View events | ✅ | ✅ |
| Register for an event | ✅ | ✅ |
| Make a donation | ✅ | ✅ |
| View donations (all) | ✅ | ❌ (own only, future) |
| Manage events (create/edit/close) | ✅ | ❌ |
| Manage beneficiaries | ✅ | ❌ |
| Manage volunteers | ✅ | ❌ |
| Manage payments | ✅ | ❌ |
| Manage users (create/edit/disable) | ✅ | ❌ |
| View audit logs | ✅ | ❌ |

### Enforcement point

Controllers check `SecurityContext.getInstance().isAdmin()` before allowing mutating operations. Example (pseudo):

```java
if (!SecurityContext.getInstance().isAdmin()) {
    throw new AuthException(AuthError.ACCESS_DENIED, "Admins only");
}
```

---

## 7. User flows

### 7.1 Console flow (`Main.java`)

1. App starts → shows `Welcome to Resala Charity System` + login prompt.
2. Options: `1) Login`, `2) Register`, `0) Exit`.
3. On successful login → role-based main menu:
   - **ADMIN:** Donation, Event, Beneficiary, Volunteer, Payment, User, Exit.
   - **USER:** Donation, Event (view/register), Profile, Exit.
4. `0)` logs out and returns to login prompt.

### 7.2 Admin JavaFX flow (`AdminGuiMain`)

1. `AdminGuiMain.launch()` → `AdminLoginView` (sign-in only; no public self-signup for admin accounts).
2. Admin enters username/password → `AuthService.login(...)` (non-`ADMIN` accounts are rejected).
3. On success → `AdminDashboardView` with tabs for all modules, including **Users** to create/manage accounts.
4. Logout button → returns to `AdminLoginView`.

### 7.3 User JavaFX flow (`UserGuiMain`)

1. `UserGuiMain.launch()` → `UserLoginView` (sign in or create a `USER` account).
2. On success → `UserDashboardView` with a minimal 3-column vertical pillar layout (using vector icons) restricted to three core actions:
   - **Volunteering:** Volunteering form to register skills and apply for open activities.
   - **Donation:** Donation form (online, check, or in-kind) with receipt preview.
   - **Account / Profile:** Persisted **Donation History**, persisted **Volunteering History**, Change Password, and **Log Out** returning to `UserLoginView`.

### 7.4 Registration flow (shared)

1. Choose "Register" → enter username, email, password, role (ADMIN/USER).
2. `AuthService.register(...)` validates uniqueness, inserts row, returns `User`.
3. Auto-log in and redirect to the appropriate dashboard for the chosen role.

---

## 8. Files to create / modify

### New files

| Path | Purpose |
|------|---------|
| `src/main/java/com/resala/auth/Role.java` | Role enum |
| `src/main/java/com/resala/auth/User.java` | User model |
| `src/main/java/com/resala/auth/PasswordHasher.java` | Hashing interface |
| `src/main/java/com/resala/auth/SimplePasswordHasher.java` | Demo implementation (pluggable) |
| `src/main/java/com/resala/auth/AuthError.java` | Error codes |
| `src/main/java/com/resala/auth/AuthException.java` | Auth exception |
| `src/main/java/com/resala/auth/AuthService.java` | Core auth logic |
| `src/main/java/com/resala/auth/SecurityContext.java` | Session holder |
| `src/main/java/com/resala/gui/AdminGuiMain.java` | Admin JavaFX launcher |
| `src/main/java/com/resala/gui/UserGuiMain.java` | User JavaFX launcher |
| `src/main/java/com/resala/gui/views/AdminLoginView.java` | Admin login view |
| `src/main/java/com/resala/gui/views/UserLoginView.java` | User login view |
| `src/main/java/com/resala/gui/views/AdminDashboardView.java` | Admin dashboard |
| `src/main/java/com/resala/gui/views/UserDashboardView.java` | User dashboard |

### Modified files

| Path | Change |
|------|--------|
| `src/main/resources/schema.sql` | Add `users` table + admin seed |
| `src/main/java/com/resala/core/DatabaseManager.java` | Add `users` migration in `migrate()` |
| `src/main/java/com/resala/Main.java` | Add login gate + role-based console menu |
| Existing controllers (`DonationController`, `EventController`, etc.) | Add `SecurityContext` role guards |
| `docs/diagrams/merged/class-diagram.mermaid` | Add auth classes (see §10) |
| `README.md` | Add auth run instructions + default credentials |

---

## 9. Testing plan

### JUnit 5 tests (`src/test/java/com/resala/auth/`)

| Test class | Coverage |
|------------|----------|
| `AuthServiceTest` | login success, login wrong password, login inactive account, register duplicate username, register duplicate email, register success, logout |
| `SecurityContextTest` | current user get/set/clear, `hasRole`, `isAdmin`, `isUser`, `isAuthenticated` |
| `PasswordHasherTest` | hash/verify round-trip |

### Manual console test

```bash
mvn -q exec:java
# 1) Register as admin
# 2) Login as admin/admin
# 3) Verify admin menu shows all modules
# 4) Logout, login as a USER, verify limited menu
```

---

## 10. Class diagram additions

The merged class diagram (`diagrams/merged/class-diagram.mermaid`) must follow the **Diagram Rule** from `AGENTS.md`:

- Show **concrete classes only** (including abstract classes).
- **No interface-inherits-interface** or interface-implements-interface relationships.
- Show an interface **only if** connected by a realization arrow to a concrete class that implements it.
- **No JavaFX boilerplate** — do not add `AdminGuiMain`, `UserGuiMain`, `Main`, or any `start()`/`main()` entry-point class.
- Show classes and real relationships: inheritance, composition, aggregation, dependency.

### Mermaid snippet to add

Add a new `namespace Auth` block:

```mermaid
namespace Auth {
  class Role {
    <<enum>>
    ADMIN
    USER
  }
  class User {
    long id
    String username
    String email
    String passwordHash
    Role role
    boolean active
    String createdAt
  }
  class PasswordHasher {
    <<interface>>
    hash(String) String
    verify(String, String) boolean
  }
  class SimplePasswordHasher {
    hash(String) String
    verify(String, String) boolean
  }
  class AuthException {
    AuthError error
    AuthError error()
  }
  class AuthError {
    <<enum>>
    INVALID_CREDENTIALS
    USERNAME_TAKEN
    EMAIL_TAKEN
    ACCOUNT_INACTIVE
  }
  class AuthService {
    Connection conn
    PasswordHasher hasher
    login(String, String) User
    register(String, String, String, Role) User
    changePassword(long, String, String) void
    logout() void
  }
  class SecurityContext {
    <<singleton>>
    User currentUser
    static getInstance() SecurityContext
    getCurrentUser() User
    setCurrentUser(User) void
    clear() void
    hasRole(Role) boolean
    isAdmin() boolean
    isAuthenticated() boolean
  }
}
```

### Relationships to add

```
PasswordHasher <|.. SimplePasswordHasher : implements
AuthService --> PasswordHasher : uses
AuthService --> SecurityContext : sets current user
SecurityContext --> User : holds
AuthException --> AuthError : carries error code
```

### Existing controller guard relationships (add as needed)

```
DonationController --> SecurityContext : checks role
EventController --> SecurityContext : checks role
BeneficiaryController --> SecurityContext : checks role
VolunteerController --> SecurityContext : checks role
PaymentController --> SecurityContext : checks role
```

> **Do not** add `Main`, `GuiMain`, `AdminGuiMain`, or `UserGuiMain` to the diagram — these are JavaFX/console entry-point scaffolding and are excluded by the Diagram Rule.

---

## 11. How to run (after implementation)

```bash
# Compile
mvn compile

# Run console app (includes login gate)
mvn -q exec:java

# Run Admin JavaFX UI
mvn javafx:run -DmainClass=com.resala.gui.AdminGuiMain

# Run User JavaFX UI
mvn javafx:run -DmainClass=com.resala.gui.UserGuiMain

# Run tests (CI)
mvn -B -q verify
```

### Default credentials (demo)

| Username | Password | Role |
|----------|----------|------|
| `admin` | `admin` | `ADMIN` |

> Change these before any production use. Password hashing is deferred for this demo.

---

## 12. Risks & future work

| Risk | Mitigation (future) |
|------|---------------------|
| Plaintext passwords (demo only) | Replace `SimplePasswordHasher` with bcrypt or Java PBKDF2; add `jbcrypt` dependency |
| No `User`↔`Volunteer`/`Donor` link | Add `volunteerId` / `donorId` nullable FKs to `users` table |
| In-memory session only | Sessions are per-process; add token-based persistence if needed |
| No password reset | Add `passwordResetToken` + expiry column later |
| No rate limiting on login | Add failed-attempt counter + lockout later |

---

*This document is a design specification. It will be updated as the feature is implemented, per the `AGENTS.md` docs-in-sync rule.*
