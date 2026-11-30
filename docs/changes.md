# Changes Plan — Closing the Doc ↔ Code Gap

**Status:** Draft for approval — created 2026-11-30
**Source audit:** [`difference.md`](./difference.md)
**Scope:** Code + docs + diagrams. Resolves every gap in `difference.md` by an explicit "implement" or "remove from docs" decision.

> **Rule for this plan:** each workstream is one commit (or PR). Because `src/` changes are involved, every workstream **must** also touch `docs/`, `diagrams/`, or `README.md` — the `pre-commit` hook enforces this (see [CONTRIBUTING.md](../CONTRIBUTING.md)).

---

## 1. Decisions at a glance

| Gap | Decision | Outcome |
|---|---|---|
| Auth / roles / login | **Implement** | `User`, `Role`, `Permission`, `Session`, `AuthService`, `PasswordHasher`, login gate in console + GUI |
| Proxy (`AdminServiceProxy`) | **Not implemented** (flagged pattern) | Role checks done directly via `Session.can(...)`; no `AdminServiceProxy` class |
| State (event lifecycle) | **Implement** | `EventState` + concrete states; `EventService` delegates transitions |
| Command (undo/redo) | **Implement** | `Command`, `CommandHistory`, concrete commands, GUI undo/redo |
| Facade | **Implement** | `AidDistributionFacade` in `beneficiary/` |
| Social Adapter | **Implement** | `ExternalSocialApi` + `SocialMediaAdapter` (replaces `SocialStrategy`) |
| Iterator | **Remove from docs/diagram** | No `VolunteerIterator`/`VolunteerCollection`/`SkillFilterIterator` |
| Template Method | **Remove from docs/diagram** | No `DonationProcessor`/`ReportGenerator` |
| `communication/` package | **Docs → `notification/`** | Rename in all docs |
| `DatabaseConnection` | **Docs → `DatabaseManager`** | Rename in all docs |
| Stale claims in `difference.md` | **Correct** | `PaymentStatus.canTransitionTo` exists; `Equal`/`Fifo` policies exist; 9 package READMEs exist |
| Merged class diagram | **Clean to AGENTS.md rule** | Remove dangling/false nodes, add implemented classes |

### Flagged design patterns — explicitly **not** implemented

The following patterns are marked `[FLAGGED: Not Covered Yet]` in `docs/plans/plans.md` and `class_diagrams.md`. Per this plan, **none of them will be implemented**. Where docs reference them, they will be removed or rewritten to match the actual code:

| Flagged pattern | Doc reference | Disposition |
|---|---|---|
| **Proxy** (`AdminServiceProxy`) | `plans.md` §4, `class_diagrams.md` Module 1 | Not implemented. Admin role checks use `Session.can(Permission)` directly in controllers. No `AdminServiceProxy` class. |
| **Template Method** (`DonationProcessor`) | `plans.md` §4, `class_diagrams.md` Module 2 | Not implemented. `DonationService` keeps plain methods. No `DonationProcessor`/`ReportGenerator`. |
| **Iterator** (`VolunteerIterator`, `VolunteerCollection`, `SkillFilterIterator`) | `plans.md` §4, `class_diagrams.md` Module 3 | Not implemented. Plain JDBC `ResultSet` + `for-each` loops remain. |

### Explicitly **not** doing (additional)
- `NonProfitFacade` — we implement the more specific `AidDistributionFacade` instead (see D6).
- Generic `LookupItem` / `LookupController` — lookup CRUD stays per-table.
- Creating a `communication/` package — stays `notification/`.
- Renaming `DatabaseManager` in code — docs change instead.

---

## 2. Constraints to respect

1. **Existing SQLite DB** at `data/resala.db`. `schema.sql` uses `CREATE TABLE IF NOT EXISTS`; adding tables is safe, but changing a `CHECK` constraint (e.g. event `status`) requires a table rebuild/migration. Prefer additive changes.
2. **AGENTS.md diagram rule** — merged diagram shows only concrete runtime classes; interfaces appear only when realized by a concrete class; no interface-inherits-interface; no JavaFX entry points (`Main`, `GuiMain`); no scaffolding.
3. **Layering** (`docs/plans/plans.md` §3): `view → controller → service → db`. Services never do I/O; views never do SQL.
4. **Tests** are JUnit 5 under `src/test/java/com/resala/`; `mvn -B -q verify` must stay green.
5. **Package READMEs** (`src/main/java/com/resala/*/README.md`) already spec most of the auth design — treat them as intent, but reconcile naming (see §3).

---

## 3. Decisions needing one-line confirmation

These are the remaining naming/semantic conflicts between docs. Recommended defaults are filled in; confirm or override before Workstream A starts.

| # | Conflict | Recommended default | Why |
|---|---|---|---|
| **D1** | `User` (class_diagrams, project_requirements) vs `Account` (model/README) | **`User`** | Matches graded docs + `users` table in `project_plan.md`; update `model/README.md` |
| **D2** | Role values: `ADMIN`/`CLIENT` (project docs) vs `ADMIN`/`STAFF`/`VOLUNTEER` (model/README) | **`ADMIN`, `STAFF`, `VOLUNTEER`** | Richer, matches "Staff and Admins must have accounts; Volunteer read-only"; "Client" = volunteer portal. Update project docs. |
| **D3** | Event states: 4 (`Planned→Open→Ongoing→Completed`) vs current 3 (`DRAFT/OPEN/CLOSED`) | **3-state** (`DraftState/OpenState/ClosedState`) | Avoids SQLite `CHECK` migration. 4-state noted as optional stretch. |
| **D4** | `SocialStrategy` vs `SocialMediaAdapter` | **Replace `SocialStrategy` with `SocialMediaAdapter`** | One social channel only; Adapter wraps the mocked API. Update `CommView` + diagram. |
| **D5** | Command scope | **`OpenEventCommand`, `CloseEventCommand`, `ArchiveDonorCommand`, `AssignVolunteerCommand`** | Covers event + donation + volunteer modules with invertible DB operations. |
| **D6** | `AidDistributionFacade` (class_diagrams) vs `NonProfitFacade` (core/README) | **`AidDistributionFacade`** | User selected the beneficiary facade; keep `NonProfitFacade` out of scope. |
| **D7** | Default admin credentials | **`admin` / `admin123`, forced password change on first login** | Demo-friendly; document in README. |
| **D8** | Empty `persistence/` package | **Delete the empty directory** | No files; avoids confusion. |

---

## 4. Workstreams

Each workstream lists: **goal → files → tasks → acceptance → docs to sync**.

### Workstream A — Auth (core, model, controller, gui, schema)

**Goal:** real login, roles, session, and role-gated admin actions.

**New files**
- `model/User.java` — `id`, `username`, `passwordHash`, `fullName`, `email`, `phone`, `Role role`, `Long volunteerId`, `boolean active`
- `model/Role.java` — enum `ADMIN`, `STAFF`, `VOLUNTEER` (+ `permissions()`)
- `model/Permission.java` — enum `MANAGE_USERS`, `MANAGE_LOOKUPS`, `MANAGE_DONATIONS`, `MANAGE_EVENTS`, `MANAGE_VOLUNTEERS`, `MANAGE_BENEFICIARIES`, `SEND_NOTIFICATIONS`, `VIEW_REPORTS`
- `core/AuthService.java` — `login(username, password)`, `logout()`, `signupVolunteer(...)`, `changePassword(...)`, `listUsers()`, `createUser(...)`, `deactivateUser(...)`
- `core/PasswordHasher.java` — PBKDF2WithHmacSHA256, format `iterations:salt:hash` (Base64)
- `core/Session.java` — singleton holding current `User`; `can(Permission)`, `require(Permission)`
- `core/AccessDeniedException.java` — unchecked
- `controller/AuthController.java` — login/logout/current-user
- `gui/views/LoginView.java` — username/password form; on success opens `AppShell`
- `src/main/resources/schema.sql` — add `users` table (see below)
- `src/test/java/com/resala/core/AuthServiceTest.java` — login success/failure, hashing round-trip, role permissions

**Modified files**
- `Main.java` — prompt for login before the module menu; pass `Session`
- `GuiMain.java` — show `LoginView` first, then build `AppShell`
- `gui/AppShell.java` — accept/read `Session`; hide admin-only nav for non-admin
- `controller/*Controller.java` — call `Session.require(Permission)` on mutating admin operations (no Proxy class — flagged pattern not implemented)
- `gui/views/LookupView.java` — route renames through `Session.require(...)`
- `README.md` — login instructions + default credentials

**Schema addition**
```sql
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY,
  username      TEXT    NOT NULL UNIQUE,
  password_hash TEXT    NOT NULL,
  full_name     TEXT    NOT NULL,
  email         TEXT,
  phone         TEXT,
  role          TEXT    NOT NULL CHECK (role IN ('ADMIN','STAFF','VOLUNTEER')),
  volunteer_id  INTEGER REFERENCES volunteers(id) ON DELETE SET NULL,
  active        INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1))
);
```
Seed the default admin **in code** (`AuthService` on startup if `users` is empty), because hashing cannot be done in SQL.

**Acceptance**
- [ ] Console app refuses to continue without a valid login.
- [ ] GUI shows `LoginView`; invalid credentials show an error; valid login opens `AppShell`.
- [ ] `ADMIN` sees admin actions; `VOLUNTEER` gets `AccessDeniedException` from `Session.require(...)`.
- [ ] Password never stored in plaintext; hash format verified by test.
- [ ] `mvn -B -q verify` green.

**Docs to sync:** `AGENTS.md` (source layout + auth note), `README.md`, `project_requirements.md` §Module 1, `project_plan.md` (`users` table + `User`), `class_diagrams.md` Module 1, `core/README.md`, `model/README.md`, `controller/README.md`, `view/README.md`.

---

### Workstream B — State (event lifecycle)

**Goal:** encapsulate event transitions in state objects instead of `if` checks in `EventService`.

**New files**
- `event/state/EventState.java` — interface: `Event.Status status()`, `void open(Event)`, `void close(Event)`, `void delete(Event)`, `void update(Event, EventRequest)`
- `event/state/DraftState.java` — can open/update/delete; cannot close
- `event/state/OpenState.java` — can close/update; cannot delete
- `event/state/ClosedState.java` — final; update limited to description
- `event/state/EventStates.java` — `forStatus(Event.Status)` factory
- `src/test/java/com/resala/event/EventStateTest.java` — legal + illegal transitions

**Modified files**
- `event/EventService.java` — `open()`, `close()`, `delete()` delegate to the resolved `EventState`; keep existing `EventError` codes/messages
- `model/Event.java` — optional: add transient `EventState state` + `transitionTo(...)` (keep `Status` enum for persistence)

**Acceptance**
- [ ] `DRAFT → OPEN → CLOSED` works; `CLOSED → OPEN` and `delete(OPEN)` throw the existing `EventException` codes.
- [ ] No new SQL columns; `CHECK (status IN ('DRAFT','OPEN','CLOSED'))` unchanged.
- [ ] Tests cover every legal/illegal pair.

**Docs to sync:** `event/README.md` (mark State done, remove "To Create"), `class_diagrams.md` Module 4, `diagrams/merged/class-diagram.mermaid`, `docs/plans/plans.md`.

> **D3 note:** if 4 states are required, this becomes a migration workstream: rebuild `events` with `CHECK (... 'ONGOING','COMPLETED')`, backfill `DRAFT→PLANNED`? No — keep `DRAFT` and add `ONGOING`/`COMPLETED`. Confirm before starting.

---

### Workstream C — Command (undo/redo)

**Goal:** a real GoF Command history (the existing `payment/PaymentCommand` is a DTO, not a Command).

**New files**
- `core/command/Command.java` — `void execute()`, `void undo()`, `String description()`
- `core/command/CommandHistory.java` — two `Deque<Command>` (undo/redo), `execute`, `undo`, `redo`, `canUndo`, `canRedo`
- `event/command/OpenEventCommand.java`, `CloseEventCommand.java`
- `donation/command/ArchiveDonorCommand.java`
- `volunteer/command/AssignVolunteerCommand.java` (undo = unassign)
- `src/test/java/com/resala/core/CommandHistoryTest.java` — execute/undo/redo ordering, redo cleared on new execute

**Modified files**
- `gui/AppShell.java` — add Undo/Redo toolbar buttons + `Ctrl+Z` / `Ctrl+Y`; log each command to `AuditLogManager`
- `gui/views/EventView.java`, `DonorView.java`, `VolunteerView.java` — route mutations through commands
- `payment/PaymentCommand.java` — add a Javadoc note: "gateway payload DTO, not the GoF Command" (do **not** rename)

**Acceptance**
- [ ] Undo reverses the last command; redo re-applies; new execute clears redo.
- [ ] Every command logs to `AuditLogManager`.
- [ ] `PaymentCommand` behavior unchanged; tests still pass.

**Docs to sync:** `core/README.md` (`command/` done), `class_diagrams.md` Module 3, merged diagram, `docs/plans/plans.md` (Command marked implemented).

---

### Workstream D — Facade (`AidDistributionFacade`)

**Goal:** one entry point for beneficiary aid distribution.

**New files**
- `beneficiary/AidDistributionFacade.java` — `previewDistribution(needTypeId, itemCount)`, `distributeByPolicy(...)`, `recordDistribution(...)`, `history(beneficiaryId)`; coordinates `BeneficiaryService`, `DistributionPolicy`, `Notifier`
- `src/test/java/com/resala/beneficiary/AidDistributionFacadeTest.java`

**Modified files**
- `controller/BeneficiaryController.java` — delegate distribution calls to the facade
- `gui/views/BeneficiaryView.java` / `view/console/ConsoleBeneficiaryView.java` — call the controller (unchanged signatures where possible)

**Acceptance**
- [ ] `BeneficiaryController` no longer calls `BeneficiaryService` distribution methods directly.
- [ ] Facade returns the same results as the current `distributeByPolicy`/`recordDistribution`.
- [ ] Notifications still fire after a distribution.

**Docs to sync:** `beneficiary/README.md` (add Facade, drop "Files to create"), `class_diagrams.md` Module 5, merged diagram.

---

### Workstream E — Social Adapter

**Goal:** give the social channel a real Adapter instead of a bare `System.out` strategy.

**New files**
- `notification/adapter/ExternalSocialApi.java` — mocked third-party API: `post(String handle, String message)`
- `notification/adapter/SocialMediaAdapter.java` — `implements NotificationStrategy`, wraps `ExternalSocialApi`, formats `@handle — subject: body`
- `src/test/java/com/resala/notification/SocialMediaAdapterTest.java`

**Modified files**
- `gui/views/CommView.java` — `new SocialStrategy()` → `new SocialMediaAdapter(new ExternalSocialApi())`
- Delete `notification/SocialStrategy.java` (D4) and update all references
- `diagrams/merged/class-diagram.mermaid` — replace `SocialStrategy` with `SocialMediaAdapter` + `ExternalSocialApi`

**Acceptance**
- [ ] Selecting "Social" in `CommView` sends through the adapter.
- [ ] Adapter is unit-tested with a fake `ExternalSocialApi`.
- [ ] No references to `SocialStrategy` remain.

**Docs to sync:** `notification/README.md`, `class_diagrams.md` Module 6, merged diagram, `docs/plans/plans.md` (Adapter marked implemented).

---

### Workstream F — Docs correction (stale claims + dropped patterns)

**Goal:** make every doc match the agreed code state.

| File | Changes |
|---|---|
| `difference.md` | Fix stale claims: `PaymentStatus` **has** `canTransitionTo`; `EqualDistributionPolicy`/`FifoDistributionPolicy` **exist**; note 9 package READMEs; mark resolved rows after workstreams land |
| `docs/plans/plans.md` | Remove "NOTE: this file is stale"; drop Iterator + Template Method + Proxy from Phase 2 table (all flagged patterns not implemented); update work split/patterns; mark State/Command/Facade/Adapter implemented; fix package layout (`notification/`, add `controller/`, `model/`, `gui/`, `view/`, delete `persistence/`) |
| `project_requirements.md` | Package tree: `communication/` → `notification/`; add `controller/`, `model/`, `gui/`, `view/`; `DatabaseConnection` → `DatabaseManager`; `MainWindow` → `AppShell`; remove Iterator + Template Method + Proxy flagged notes (all flagged patterns not implemented); states 3 (or 4 per D3) |
| `project_plan.md` | Table structure: `users` replaces `lookup_items`; event `state` values; remove flagged Iterator/Template Method; module dependency `communication/` → `notification/`; `DatabaseConnection`/`User` naming |
| `class_diagrams.md` | Delete Template Method block (`DonationProcessor`, `StandardDonationProcessor`); delete Iterator block (`VolunteerIterator`, `VolunteerCollection`, `SkillFilterIterator`); keep `[FLAGGED]` for Proxy (not implemented); rename `communication/`→`notification/`, `DatabaseConnection`→`DatabaseManager`; add State/Command/Facade/Adapter/User classes; fix `<<abstract>>` on `Donation` |
| `README.md` | Add login/default credentials (D7), GUI flow, and `mvn -B -q verify` |
| `AGENTS.md` | Update source layout (add `model/`, `gui/`, `view/`, `controller/`; remove empty `persistence/`); add auth + pattern status; keep diagram rule |
| Package READMEs | `core/` (auth/command done), `controller/` (AuthController/AdminController), `model/` (`User` not `Account`, Role values), `notification/` (Adapter), `beneficiary/` (Facade), `event/` (State done), `volunteer/` (confirm "No Iterator" wording), `view/` (login), `donation/` (note `PaymentCommand` is a DTO) |

**Acceptance**
- [ ] `grep -rn "DonationProcessor\|VolunteerIterator\|Template Method\|SkillFilterIterator" --include=*.md` returns nothing except historical notes in `difference.md`.
- [ ] `grep -rn "DatabaseConnection\|communication/" --include=*.md` only in historical context.
- [ ] No doc claims a class that doesn't exist.

---

### Workstream G — Merged diagram cleanup + regenerate

**File:** `diagrams/merged/class-diagram.mermaid` (+ regenerate `class-diagram.png` / `.svg`).

**Tasks**
- [ ] Remove `<<abstract>>` from `Donation` (it is concrete in code).
- [ ] Remove `SocialStrategy`; add `SocialMediaAdapter` + `ExternalSocialApi` with `SocialMediaAdapter ..|> NotificationStrategy` and `SocialMediaAdapter --> ExternalSocialApi : adapts`.
- [ ] Add State: `EventState` interface + `DraftState`/`OpenState`/`ClosedState`, realized by concrete states; `EventService --> EventState`.
- [ ] Add Command: `Command` interface + `CommandHistory` + concrete commands.
- [ ] Add Facade: `AidDistributionFacade`; `BeneficiaryController --> AidDistributionFacade`.
- [ ] Add auth: `User`, `Role`, `Session`, `AuthService`. (No `AdminServiceProxy`/`RealAdminService` — Proxy is a flagged pattern, not implemented.)
- [ ] Fix dangling `FeedObserver`: connect it to `DonationSubject`/`EventSubject` (as `AppShell` does) or remove it.
- [ ] Keep every `<<interface>>` only if a concrete class realizes it; delete any interface-only nodes.
- [ ] Regenerate images: `npx @mermaid-js/mermaid-cli -i class-diagram.mermaid -o class-diagram.svg` (and `.png`).
- [ ] Verify the render (open SVG) — no broken arrows.

**Acceptance**
- [ ] Diagram matches the AGENTS.md rule.
- [ ] Every class in the diagram exists in `src/main/java`; every implemented pattern appears once.
- [ ] `class-diagram.svg`/`.png` regenerated from the edited mermaid.

---

## 5. Execution order

| Milestone | Workstreams | Gate |
|---|---|---|
| **M0** | Confirm §3 decisions; Workstream F (docs correction) | Docs no longer claim dropped patterns |
| **M1** | A (auth + proxy) | Login works in console + GUI; `verify` green |
| **M2** | B (state) | Transition tests green |
| **M3** | C (command) | Undo/redo tests green |
| **M4** | D (facade) | Distribution tests green |
| **M5** | E (social adapter) | Adapter test green |
| **M6** | G (diagram) + final F pass | Diagram renders; docs match code |
| **M7** | Full `mvn -B -q verify` + manual GUI smoke test | Ready to commit |

> **Doc-sync per milestone:** because the hook blocks `src/` commits without doc changes, each milestone commits its own doc updates (the F table row for that module), not all at M6.

---

## 6. Definition of done

- [ ] `mvn -B -q verify` passes (all existing + new tests).
- [ ] Console and GUI both require login; roles enforced.
- [ ] State, Command, Facade, Adapter each implemented once, in the documented place. Proxy, Template Method, Iterator — flagged patterns, not implemented.
- [ ] No `Iterator` or `Template Method` remains in code **or** docs.
- [ ] `difference.md` reflects reality (stale claims fixed, resolved rows marked).
- [ ] `diagrams/merged/class-diagram.mermaid` passes the AGENTS.md rule and images are regenerated.
- [ ] `pre-commit` hook passes without `--no-verify`.
- [ ] `README.md` documents login, default credentials, and run commands.

---

## 7. Risks / watch-outs

| Risk | Mitigation |
|---|---|
| SQLite `CHECK` on event status blocks 4-state | Ship 3-state (D3); 4-state only with a table rebuild migration |
| Undo of DB writes is not always invertible | Restrict commands to invertible ops (open/close, archive/unarchive, assign/unassign) |
| Auth touches every controller | Do A first; gate at controller boundary, not in services |
| Diagram drifts again | Regenerate in the same commit as code (hook already forces a docs/diagram touch) |
| `PaymentCommand` name collision | Keep it; document it as a DTO, not GoF Command |
| Default admin password in repo | Seed only for demo; document "change on first login" (D7) |

---

## 8. Traceability: `difference.md` → this plan

| `difference.md` item | Resolved by |
|---|---|
| §2 auth / roles | A |
| §2 Proxy | Not implemented (flagged pattern) |
| §2 State | B |
| §2 Command (partial) | C |
| §2 Facade | D |
| §2 Adapter (social) | E |
| §2 Iterator | F (remove) |
| §2 Template Method | F (remove) |
| §2 `communication/` package | F |
| §2 `DatabaseConnection` naming | F |
| §2 `DonationProcessor` | F (remove) |
| §5.1 core auth/Proxy | Auth implemented (A); Proxy not implemented (flagged) |
| §5.3 volunteer Iterator | F (remove) |
| §5.4 event State | B |
| §5.5 `AidDistributionFacade` | D |
| §5.6 `SocialMediaAdapter` | E |
| §6 CR6 `LookupView` | F (note it exists) |
| §7 diagram gaps | G |
| §8 recommended actions 1–10 | A–G |

---

**Next action:** confirm §3 (D1–D8). Once confirmed, start **M0** (docs correction) and then **Workstream A**.
