# Difference Between Documentation and Actual Implementation

**Status:** Draft — Last verified against `src/main/java` and `docs/` on 2026-11-30  
**Purpose:** Catalog every gap between what the docs describe and what the code actually implements, so the team can decide what to fix (docs vs. code).

---

## 1. Documents Reviewed

| Doc file | Path | Notes |
|---|---|---|
| AGENTS.md | `AGENTS.md` | Agent instructions; describes build, run, diagram rules |
| README.md | `README.md` | Build/run instructions, DB location |
| Plans | `docs/plans/plans.md` | Project plans, work split, pattern mapping, timeline |
| Requirements | `docs/requirements/client-requirements.md` | Client requirements traceability to modules |
| Class diagrams | `diagrams/merged/class-diagram.mermaid` | Merged mermaid UML |
| Diagrams (generated) | `diagrams/generated/` | Per-module dot/puml/svg/png |
| Class diagram guide | `class_diagrams.md` | Detailed per-module mermaid diagrams (course spec framing) |
| Requirements spec | `project_requirements.md` | Course requirements, 6-member module division, flagged patterns |
| Project plan | `project_plan.md` | Dev & design plan, table structure, milestones |

---

## 2. Summary of Major Gaps

| Area | Docs say | Code actually does | Severity |
|---|---|---|---|
| Package layout | `core/`, `payment/`, `donation/`, `volunteer/`, `event/`, `beneficiary/`, `communication/` | Same package names exist, but `communication/` is merged into `notification/`; no `Facade` class; no `User`/`Auth` classes | High |
| User auth / roles | Login, Admin vs Client roles, `MainWindow`, `LoginView` | No auth, no roles, no `User` class; console menu + JavaFX GUI without login gate | High |
| Proxy pattern | `AdminActionProxy` for role-based access control (Phase 2, FLAGGED) | Not implemented anywhere | High |
| Template Method | `DonationProcessor` with fixed steps (Phase 2, FLAGGED) | Not implemented; `DonationService` has plain methods | Medium |
| Iterator pattern | `VolunteerIterator`, `VolunteerCollection`, `SkillFilterIterator` (Phase 2, FLAGGED) | Not implemented; plain JDBC queries + `for-each` loops | Medium |
| State pattern | `EventState`: Planned → Open → Ongoing → Completed | `Event.Status` enum with DRAFT/OPEN/CLOSED only; no state objects, no transitions | Medium |
| Façade pattern | `AidDistributionFacade` coordinating aid | `BeneficiaryService` handles distribution directly; no façade class | Medium |
| Adapter (social) | `SocialMediaAdapter` wrapping `ExternalSocialApi` | Not implemented; only `FakePaymentGatewayAdapter` exists | Low |
| Lookup table CRUD | `LookupView`, `LookupController`, generic `LookupItem` per-category | Lookup CRUD exists per-table via controllers (event types, skills, need types) but no generic `LookupItem`/`LookupController` | Medium |
| `communication/` package | Member 6 owns a separate `communication/` package | Package does not exist; notification code lives in `notification/` | Medium |
| `DatabaseConnection` class | Docs name it `DatabaseConnection` | Actual class is `DatabaseManager` | Low |
| `DonationProcessor` | Abstract template-method class | Does not exist | Medium |

---

## 3. Package & Module Layout Differences

### Docs: `project_requirements.md` / `project_plan.md` (6 modules + cross-cutting payment)

```
src/
├── Main.java
├── GuiMain.java
├── core/            (Member 1)
├── payment/         (Cross-cutting)
├── donation/        (Member 2)
├── volunteer/       (Member 3)
├── event/           (Member 4)
├── beneficiary/     (Member 5)
└── communication/   (Member 6)
```

### Actual: `src/main/java/com/resala/`

```
Main.java
GuiMain.java
beneficiary/
controller/
core/
donation/
event/
gui/
model/
notification/
payment/
persistence/
view/
volunteer/
```

### Specific differences

1. **`communication/` does not exist.** Docs describe a Member 6-owned `communication/` package with `NotificationContext`, `ExternalSocialApi`, `SocialMediaAdapter`. The code has `notification/` instead, containing `Notifier`, `NotificationStrategy`, `EmailStrategy`, `SmsStrategy`, `SocialStrategy`, plus the Observer subjects/observers (`DonationSubject`, `EventSubject`, etc.). There is **no** `ExternalSocialApi` and **no** `SocialMediaAdapter`.

2. **`controller/` package exists but is not in the docs' module layout.** The docs' package list omits `controller/` entirely, yet the code puts `DonationController`, `EventController`, `VolunteerController`, `BeneficiaryController`, `PaymentController` there.

3. **`persistence/` package exists but is empty.** `src/main/java/com/resala/persistence/` has 0 files. JDBC is used directly in services.

4. **`gui/` package exists.** Contains `AppShell`, `BaseView`, `Refreshable`, plus `components/` and `views/`. Docs describe `MainWindow`, `LoginView`, `LookupView` as JavaFX classes but the actual JavaFX view classes are different names (`DashboardView`, `CommView`, `DonorView`, `LookupView`, `AuditLogView`, etc.).

5. **`model/` package exists.** Docs describe `User`, `LookupItem`, `AdminAction` in core; actual model has `Donor`, `DonationType`, `Event`, `EventType`, `Skill`, `Volunteer`, `VolunteerEventAssignment`, `Beneficiary`, `NeedType`, `Distribution`, `AuditLog` — no `User` class at all.

---

## 4. Pattern-by-Pattern Comparison

### Phase 1 patterns (per `plans.md` §4)

| Pattern | Doc location | Implemented? | Actual class(es) | Gap / notes |
|---|---|---|---|---|
| Singleton | DB connection / config | Yes | `DatabaseManager.getInstance()`, `ConfigManager.getInstance()`, `AuditLogManager.getInstance()` | Doc calls it `DatabaseConnection`; code uses `DatabaseManager` |
| Factory | Donation types | Yes | `DonationFactory.create(...)` returns `OnlineDonation`/`CheckDonation`/`InKindDonation` | Matches doc |
| Decorator | Donation add-ons / receipts | Yes | `ReceiptDecorator`, `TaxReceiptDecorator`, `ThankYouReceiptDecorator` | Doc names them `TaxInfoDecorator`/`ThankYouNoteDecorator`; code uses `TaxReceiptDecorator`/`ThankYouReceiptDecorator` |
| Observer | Donation/event updates | Yes | `DonationService implements DonationSubject`, `EventService implements EventSubject`, observers `ThankYouNotificationObserver`, `EventNotificationObserver` | Matches doc broadly |
| Strategy | Notification channels | Yes | `Notifier` holds a `NotificationStrategy`; `EmailStrategy`/`SmsStrategy`/`SocialStrategy` | Matches doc |
| State | Event status | **No** | `Event.Status` is a plain enum (`DRAFT`/`OPEN`/`CLOSED`) | Doc plans `EventState` interface + `PlannedState`/`OpenState`/`OngoingState`/`CompletedState`; not implemented |
| Proxy | Admin access control | **No** | None | Doc plans `AdminService`/`AdminServiceProxy`; not implemented anywhere |
| Command | Undo/redo + action log | **Partial** | `PaymentCommand` (record) exists; no `CommandHistory`, no undo/redo | Doc plans `Command` interface + `CommandHistory` with two deques |
| Adapter | Fake payment gateway | Yes | `FakePaymentGatewayAdapter implements PaymentGateway` wrapping `FakePaymentProvider` | Matches doc |
| Facade | UI entry point | **No** | No `NonProfitFacade` class | `Main`/`GuiMain` wire services directly; no façade |
| Template Method | Reports / receipts | **No** | `DonationService` has plain methods | Doc plans `abstract ReportGenerator` / `DonationProcessor` |
| Iterator | Loop over donations/volunteers | **No** | Plain JDBC `ResultSet` + `ArrayList` | Doc plans custom `Iterable<T>`/`Iterator<T>` |

---

## 5. Module-Specific Differences

### 5.1 Core (`core/`) — Member 1

| Docs say | Code actually | Gap |
|---|---|---|
| `DatabaseConnection` singleton | `DatabaseManager` singleton | Renamed; behavior matches |
| `User` class with `role` (ADMIN/CLIENT), login | No `User` class, no auth, no roles | **Not implemented** — entire auth layer missing |
| `AdminAction` / `RealAdminAction` / `AdminActionProxy` (Proxy) | None | **Not implemented** |
| `LookupController`, `LookupItem`, `LoginView`, `MainWindow` | Controllers exist but no generic `LookupController`/`LookupItem`; JavaFX `AppShell` replaces `MainWindow` | Partially implemented under different names |
| `TransactionManager`, `ConfigManager`, `AuditLogManager` | All present and implemented | Matches |

### 5.2 Donation (`donation/`) — Member 2

| Docs say | Code actually | Gap |
|---|---|---|
| `DonationFactory.createDonation(...)` static | `DonationFactory.create(DonationRequest)` instance method | Signature differs; behavior matches |
| `Receipt` / `BasicReceipt` / `ReceiptDecorator` / `TaxInfoDecorator` / `ThankYouNoteDecorator` | `Receipt` / `BasicReceipt` / `ReceiptDecorator` / `TaxReceiptDecorator` / `ThankYouReceiptDecorator` | Decorator names differ (`TaxInfoDecorator` → `TaxReceiptDecorator`) |
| `DonationProcessor` / `StandardDonationProcessor` (Template Method) | None | **Not implemented** |
| `DonationService.yearlyStatement(donorId, year)` | Present — `yearlyStatement(long, int)` returning formatted text | Matches client requirement CR1 |
| `Donation` abstract class with `getDetails()`, `getAmount()` | `Donation` is a concrete class (not abstract); fields differ from docs | Class is concrete, not abstract as diagram shows |

### 5.3 Volunteer (`volunteer/`) — Member 3

| Docs say | Code actually | Gap |
|---|---|---|
| `VolunteerIterator`, `VolunteerCollection`, `SkillFilterIterator` (Iterator) | None | **Not implemented** |
| `VolunteerCommand`, `AssignTaskCommand`, `LogHoursCommand`, `CommandInvoker` (Command) | None | **Not implemented** — no undo/redo |
| `Volunteer` with `userId`, `skills`, `totalHours`, `generateCertificateText()` | `Volunteer` has no `userId`, no `skills` field, no `totalHours`; certificate via `VolunteerService.certificate()` + `CertificateGenerator` | Fields differ; certificate exists but via service |
| `VolunteerService.validateAssignment(...)` | Present — `assign(volunteerId, eventId, skillId)` calls `validateAssignment(...)` | Matches client requirement CR2 |
| `CertificateGenerator.generate(...)` | Present in `volunteer/helpers/CertificateGenerator.java` | Matches client requirement CR3 |

### 5.4 Event (`event/`) — Member 4

| Docs say | Code actually | Gap |
|---|---|---|
| `EventState` interface + `PlannedState`/`OpenState`/`OngoingState`/`CompletedState` (State) | `Event.Status` enum (`DRAFT`/`OPEN`/`CLOSED`) only | **Not implemented** — no state objects or transitions |
| `EventSubject` / `EventObserver` / `AttendeeObserver` (Observer) | `EventSubject` / `EventObserver` / `EventNotificationObserver` | `AttendeeObserver` renamed to `EventNotificationObserver` |
| `Event` holds `state`, `observers`, `advanceState()` | `Event` is a model POJO; state logic in `EventService` | Pattern split across service, not on `Event` itself |

### 5.5 Beneficiary (`beneficiary/`) — Member 5

| Docs say | Code actually | Gap |
|---|---|---|
| `AidDistributionFacade` (Façade) | None | **Not implemented** — `BeneficiaryService` handles distribution directly |
| `AidDistribution` class | `Distribution` class | Renamed |
| `Beneficiary` with `userId`, `needId`, `status`, `impactNotes` | `Beneficiary` with `needTypeId`, `status`, `notes`, `impactScore` | Fields renamed |
| `recordDistribution(...)`, `distributeByPolicy(...)`, `previewDistribution(...)` | All present in `BeneficiaryService` | Matches client requirement CR5 |

### 5.6 Communication / Notification (`notification/`) — Member 6

| Docs say | Code actually | Gap |
|---|---|---|
| `communication/` package | `notification/` package | Renamed |
| `NotificationContext` | `Notifier` | Renamed; holds `NotificationStrategy` |
| `NotificationStrategy.send(int recipientId, String message)` | `NotificationStrategy.send(String recipient, String subject, String body)` | Signature differs (added subject, String recipient) |
| `SocialMediaAdapter` + `ExternalSocialApi` (Adapter) | None | **Not implemented** |
| `EmailStrategy`, `SmsStrategy` | Present | Matches |
| `Notifier.notifyUser(...)` | `Notifier.send(...)` + `setStrategy(...)` | Renamed |

### 5.7 Payment (cross-cutting)

| Docs say | Code actually | Gap |
|---|---|---|
| `PaymentStatus` enum with `canTransitionTo(...)` (State) | `PaymentStatus` enum (`PENDING`/`PAID`/`FAILED`) but no `canTransitionTo` | Partial — enum exists, state transitions not encapsulated |
| `PaymentMethod` strategies (Cash 0%, Card 2.75%, Wallet 1.5%) | Present: `CashPaymentMethod`, `CardPaymentMethod`, `WalletPaymentMethod` | Matches |
| `FakePaymentGatewayAdapter` wrapping `FakePaymentProvider` | Present | Matches |
| `PaymentCommand` (Command) | Present as a `record` | Matches |
| `PaymentSettlement` / `DonationPaymentSettlement` | Present | Matches |
| `TransactionManager` | Present | Matches |

---

## 6. Client Requirements Traceability Gaps (`docs/requirements/client-requirements.md`)

The requirements doc traces each client need to specific method signatures. Gaps where the trace target doesn't exist in code:

| CR | Doc target | Exists in code? | Notes |
|---|---|---|---|
| CR1 | `DonationService.yearlyStatement(donorId, year)` | ✅ Yes | Implemented |
| CR2 | `VolunteerService.validateAssignment(...)` | ✅ Yes | Private method `validateAssignment`; exposed via `assign(...)` |
| CR3 | `CertificateGenerator.generate(...)`, `VolunteerService.certificate(...)` | ✅ Yes | Both exist |
| CR4 | `EventSubject` + `EventNotificationObserver` | ✅ Yes | Both exist |
| CR5 | `BeneficiaryService.recordDistribution(...)`, `/distributeByPolicy(...)` | ✅ Yes | `recordDistribution` and `distributeByPolicy` exist (no HTTP endpoint) |
| CR6 | `LookupView`, `EventController.renameEventType(...)`, `VolunteerController.renameSkill(...)` | ⚠️ Partial | `renameEventType` and `renameSkill` exist; no generic `LookupView` class |
| CR7 | `NotificationStrategy` + `EmailStrategy`/`SmsStrategy`/`SocialStrategy`, `Notifier` | ✅ Yes | All exist |

**Note:** The requirements doc references `FR-D6`, `FR-V4`, etc. (functional requirement IDs) but no `FR-*` source document exists in the repo to cross-check.

---

## 7. Diagram Gaps (`diagrams/merged/class-diagram.mermaid`)

Per the AGENTS.md diagram rule, diagrams must show only concrete runtime classes and meaningful relationships. Issues found:

1. **Interfaces shown standalone.** `DonationSubject`, `DonationObserver`, `EventSubject`, `EventObserver`, `NotificationStrategy`, `DistributionPolicy`, `PaymentGateway`, `PaymentSettlement`, `PaymentMethod` are shown as `<<interface>>` nodes. Some are connected only to other interfaces (e.g., interface-inherits-interface), which the diagram rule forbids.

2. **Missing implemented classes.** `EqualDistributionPolicy` and `FifoDistributionPolicy` are drawn but do not exist in code — only `ByNeedDistributionPolicy` exists.

3. **Missing real classes.** `AuditLogManager`, `TransactionManager`, `ConfigManager` are shown but the diagram omits `Notifier` wiring to the three strategies as realization arrows in places.

4. **No `User`/`Auth` classes** (correct per rule — they don't exist), but the diagram also lacks the JavaFX entry points (`Main`, `GuiMain`, `AppShell` is shown though), which the rule says to exclude.

5. **Relationship direction.** `FeedObserver ..|> DonationObserver` and `FeedObserver ..|> EventObserver` show `FeedObserver` implementing two observer interfaces, but `FeedObserver` is not connected to any concrete subject, making it a dangling observer node.

---

## 8. Recommended Actions

| # | Action | Fix docs or fix code? | Priority |
|---|---|---|---|
| 1 | Implement auth (`User`, roles, login gate) or remove auth from docs | Fix code | High |
| 2 | Implement `Proxy` (`AdminServiceProxy`) or remove from docs/diagram | Fix code or docs | High |
| 3 | Implement `State` for events or remove from docs/diagram | Fix code or docs | Medium |
| 4 | Implement `Iterator` for volunteers or remove from docs/diagram | Fix code or docs | Medium |
| 5 | Implement `Template Method` (`DonationProcessor`) or remove from docs/diagram | Fix code or docs | Medium |
| 6 | Implement `Façade` (`AidDistributionFacade`) or remove from docs/diagram | Fix code or docs | Medium |
| 7 | Implement social `Adapter` or remove from docs/diagram | Fix code or docs | Low |
| 8 | Rename `DatabaseConnection` → `DatabaseManager` in docs (or vice versa) | Fix docs | Low |
| 9 | Update `class_diagrams.md` and `project_requirements.md` to match actual package names (`notification/` not `communication/`, `controller/` added) | Fix docs | Medium |
| 10 | Clean up `diagrams/merged/class-diagram.mermaid` per AGENTS.md diagram rule (remove standalone interfaces, remove non-existent `EqualDistributionPolicy`/`FifoDistributionPolicy`) | Fix docs | Medium |

---

**Next step:** Decide per gap whether to update the code to match the docs, or update the docs to match the code. Then update `AGENTS.md`/`README.md` if the docs-in-sync rule requires it.

