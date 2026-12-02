# Class Design by Module

**Status:** Target design — current code plus the changes in [`changes.md`](./changes.md)
**Last verified against code:** 2026-11-30 (`src/main/java/com/resala`)
**Sources:** [`changes.md`](./changes.md), [`difference.md`](./difference.md), source tree, package READMEs

This document is the design blueprint for the class structure. It is written **from the design down to the code**, not as a description of every existing file. Read it as: “these are the classes we need, these are their responsibilities, and these are the relationships that matter.”

---

## How to read this document

| Marker | Meaning |
|---|---|
| `<<interface>>` | A contract with at least one concrete implementation in this design |
| `<<abstract>>` | An abstract base class |
| `<<enumeration>>` | A Java enum |
| `<<record>>` | A Java record / immutable DTO |
| No marker | A concrete class or record |

Every class shown here is part of the target design. There is no separate status styling or status column; implement the diagram as drawn.

Rules applied throughout:

- **No interface-only decoration.** An interface appears only when a concrete class implements it and the relationship carries runtime meaning.
- **No interface-extends-interface arrows.** If two contracts overlap, one is dropped or merged instead of drawing an inheritance chain with no runtime value.
- **No framework entry points.** `Main`, `GuiMain`, and JavaFX `Application` boilerplate are intentionally absent.
- **Dropped patterns are explicit.** `AdminServiceProxy` (Proxy), `DonationProcessor` / `ReportGenerator` (Template Method), `VolunteerIterator` / `VolunteerCollection` / `SkillFilterIterator` (Iterator), and `SocialStrategy` are **not** part of this design. See [`changes.md`](./changes.md) §1.
- **Layering:** `view → controller → service → DatabaseManager`. Views do I/O, controllers translate input, services own rules and SQL, `DatabaseManager` owns the connection.

### Naming reconciliation

| Docs used to say | This design uses | Reason |
|---|---|---|
| `DatabaseConnection` | `DatabaseManager` | Matches the actual singleton |
| `communication/` | `notification/` | Package already exists under this name |
| `Account` | `User` | Matches `changes.md` D1 |
| `ADMIN` / `CLIENT` | `ADMIN` / `STAFF` / `VOLUNTEER` | Matches `changes.md` D2 |
| `NotificationContext` | `Notifier` | Existing class |
| `MainWindow` | `AppShell` | Existing JavaFX shell |
| `AidDistribution` | `Distribution` | Existing model |
| `TaxInfoDecorator` / `ThankYouNoteDecorator` | `TaxReceiptDecorator` / `ThankYouReceiptDecorator` | Existing classes |

### What changed from `class_diagrams.md`

| Old diagram | This document |
|---|---|
| `AdminAction` / `RealAdminAction` / `AdminActionProxy` | Removed. Role checks use `Session.require(Permission)` |
| `DonationProcessor` / `StandardDonationProcessor` | Removed. `DonationService` keeps plain methods |
| `VolunteerIterator` / `VolunteerCollection` / `SkillFilterIterator` | Removed. `searchBySkill` is a SQL query |
| `SocialStrategy` | Replaced by `SocialMediaAdapter` + `ExternalSocialApi` |
| 4-state event lifecycle (`PLANNED`/`OPEN`/`ONGOING`/`COMPLETED`) | 3-state (`DRAFT`/`OPEN`/`CLOSED`) to avoid a SQLite `CHECK` migration |
| `DatabaseConnection`, `communication/`, `Account`, `MainWindow` | `DatabaseManager`, `notification/`, `User`, `AppShell` |
| One large diagram per module | Large modules split into focused sub-diagrams (2A–2C, 3A–3C, 7A–7B, 8A–8B) |
| Interfaces drawn as standalone nodes | Interfaces appear only with a concrete implementation |

---

## Module map

| # | Module | Package(s) | Patterns that matter | Workstream |
|---|---|---|---|---|
| 0 | Core, auth, commands | `core/`, `model/User` | Singleton, RBAC session, Command | A, C |
| 1 | Domain model | `model/` | — (plain data) | — |
| 2 | Donation | `donation/` | Factory, Decorator, Observer subject | — |
| 3 | Payment | `payment/` | Strategy, Adapter, enum State, DTO | — |
| 4 | Event | `event/` | Observer subject, State | B |
| 5 | Volunteer | `volunteer/` | — (no Iterator) | — |
| 6 | Beneficiary | `beneficiary/` | Strategy, Facade | D |
| 7 | Notification | `notification/` | Strategy, Adapter, Observer | E |
| 8 | Presentation | `controller/`, `gui/`, `view/` | MVC, Abstract Factory | A, C |

---

## Module 0A — Core infrastructure and authentication

**Package:** `com.resala.core` (+ `User`, `Role`, `Permission` in `com.resala.model`)
**Patterns:** Singleton (`ConfigManager`, `DatabaseManager`, `AuditLogManager`, `Session`), role-based access control
**Workstream:** A (auth)

| Class | Responsibility |
|---|---|
| `ConfigManager` | Loads `config.properties` once |
| `DatabaseManager` | Opens SQLite, applies `schema.sql`, runs additive migrations |
| `TransactionManager` | Runs a `Supplier<T>` inside a commit/rollback boundary |
| `AuditLogManager` | In-memory, capped audit feed for the UI |
| `User` | Login identity: username, hash, role, optional volunteer link |
| `Role` | `ADMIN`, `STAFF`, `VOLUNTEER`; owns its permission set |
| `Permission` | The actions a role may perform |
| `Session` | Holds the current `User`; `can` / `require` |
| `AuthService` | Login, logout, signup, password change, user admin |
| `PasswordHasher` | PBKDF2 hash/verify in `iterations:salt:hash` format |
| `AccessDeniedException` | Unchecked exception thrown by `Session.require` |
| `AuthController` | Thin controller used by both UIs |

```mermaid
classDiagram
direction LR

class ConfigManager {
    <<singleton>>
    -ConfigManager instance
    -Properties props
    -ConfigManager()
    +getInstance() ConfigManager
    +get(String key) String
}

class DatabaseManager {
    <<singleton>>
    -DatabaseManager instance
    -Connection connection
    -DatabaseManager()
    +getInstance() DatabaseManager
    +getConnection() Connection
    +close() void
    -runScript(String resourcePath) void
    -migrate(Connection connection) void
}

class TransactionManager {
    -Connection connection
    +inTransaction(Supplier~T~ work) T
}

class AuditLogManager {
    <<singleton>>
    -AuditLogManager INSTANCE
    -ObservableList~AuditLog~ logs
    -AuditLogManager()
    +getInstance() AuditLogManager
    +log(String pattern, String module, String category, String recipient, String summary, String details) void
    +getLogs() ObservableList~AuditLog~
    +clear() void
}

class User {
    -long id
    -String username
    -String passwordHash
    -String fullName
    -String email
    -String phone
    -Role role
    -Long volunteerId
    -boolean active
    +getId() long
    +getUsername() String
    +getRole() Role
    +isActive() boolean
    +has(Permission permission) boolean
}

class Role {
    <<enumeration>>
    ADMIN
    STAFF
    VOLUNTEER
    +permissions() Set~Permission~
}

class Permission {
    <<enumeration>>
    MANAGE_USERS
    MANAGE_LOOKUPS
    MANAGE_DONATIONS
    MANAGE_EVENTS
    MANAGE_VOLUNTEERS
    MANAGE_BENEFICIARIES
    SEND_NOTIFICATIONS
    VIEW_REPORTS
}

class Session {
    <<singleton>>
    -Session instance
    -User currentUser
    -Session()
    +getInstance() Session
    +login(User user) void
    +logout() void
    +currentUser() User
    +can(Permission permission) boolean
    +require(Permission permission) void
}

class AuthService {
    -Connection conn
    -PasswordHasher hasher
    +login(String username, String password) User
    +logout() void
    +signupVolunteer(String username, String password, String fullName, String email, String phone, long volunteerId) User
    +changePassword(long userId, String oldPassword, String newPassword) void
    +listUsers() List~User~
    +createUser(User user, String password) User
    +deactivateUser(long userId) void
    +seedDefaultAdmin() void
}

class PasswordHasher {
    +hash(String password) String
    +verify(String password, String storedHash) boolean
}

class AccessDeniedException {
}

class AuthController {
    -AuthService authService
    +login(String username, String password) User
    +logout() void
    +currentUser() User
}

DatabaseManager --> ConfigManager : reads db.url
AuthService --> PasswordHasher : hashes/verifies
AuthService --> User : authenticates/creates
AuthService ..> AccessDeniedException : throws
Session --> User : holds current
Session ..> Permission : checks
User --> Role
Role ..> Permission : grants
AuthController --> AuthService
AuthController ..> Session : updates
```

**Design notes**

- The `users` table is the only schema addition; seed the default admin **in code** because SQL cannot hash a password (`changes.md` D7).
- Controllers call `Session.require(...)` on mutating operations. There is **no** `AdminServiceProxy`; that pattern is explicitly out of scope.
- `User.volunteerId` is nullable and links a `VOLUNTEER` login to an existing `Volunteer` row. Donors and beneficiaries do not get accounts.
- `AuditLogManager` currently depends on JavaFX `ObservableList`; that is existing behaviour, not a new design decision.

---

## Module 0B — Command history (undo/redo)

**Package:** `com.resala.core.command` (+ concrete commands in their owning modules)
**Pattern:** Command
**Workstream:** C

| Class | Responsibility |
|---|---|
| `Command` | `execute`, `undo`, `description` |
| `CommandHistory` | Two deques; executes, undoes, redoes, clears redo on new execute |
| `OpenEventCommand` | Opens an event; undo restores the previous status |
| `CloseEventCommand` | Closes an event; undo restores the previous status |
| `ArchiveDonorCommand` | Archives a donor; undo restores the previous `active` flag |
| `AssignVolunteerCommand` | Assigns a volunteer; undo removes the assignment |

```mermaid
classDiagram
direction LR

class Command {
    <<interface>>
    +execute() void
    +undo() void
    +description() String
}

class CommandHistory {
    -Deque~Command~ undoStack
    -Deque~Command~ redoStack
    +execute(Command command) void
    +undo() void
    +redo() void
    +canUndo() boolean
    +canRedo() boolean
}

class OpenEventCommand {
    -EventService events
    -long eventId
    -Event.Status previousStatus
    +execute() void
    +undo() void
    +description() String
}

class CloseEventCommand {
    -EventService events
    -long eventId
    -Event.Status previousStatus
    +execute() void
    +undo() void
    +description() String
}

class ArchiveDonorCommand {
    -DonationService donations
    -long donorId
    -boolean previousActive
    +execute() void
    +undo() void
    +description() String
}

class AssignVolunteerCommand {
    -VolunteerService volunteers
    -int volunteerId
    -int eventId
    -int skillId
    -Integer assignmentId
    +execute() void
    +undo() void
    +description() String
}

class EventService
class DonationService
class VolunteerService

CommandHistory o-- Command : undo/redo stacks
Command <|.. OpenEventCommand
Command <|.. CloseEventCommand
Command <|.. ArchiveDonorCommand
Command <|.. AssignVolunteerCommand
OpenEventCommand --> EventService
CloseEventCommand --> EventService
ArchiveDonorCommand --> DonationService
AssignVolunteerCommand --> VolunteerService
```

**Design notes**

- `PaymentCommand` is **not** part of this hierarchy. It is a record used as the payment-gateway payload DTO. Keep the name, add a Javadoc note, do not rename it.
- The current services do not expose the inverse operations the commands need. Add these narrow service hooks while implementing Workstream C:
  - `EventService.restoreStatus(long eventId, Event.Status status)` — restores the exact previous state, not just “the opposite transition”.
  - `DonationService.setDonorActive(long donorId, boolean active)` — unarchive.
  - `VolunteerService.unassign(int assignmentId)` — removes the assignment created by `AssignVolunteerCommand`.
- `CommandHistory.execute` clears the redo stack. Every command logs through `AuditLogManager`; the GUI adds `Ctrl+Z` / `Ctrl+Y` and toolbar buttons.

---

## Module 1 — Domain model

**Package:** `com.resala.model`
**Pattern:** none — plain data with validation only

| Class | Key fields |
|---|---|
| `Donor` | `id`, `name`, `type`, `email`, `phone`, `active` |
| `Volunteer` | `id`, `name`, `email`, `phone`, `available` |
| `Skill` | `id`, `name` |
| `Event` | `id`, `title`, `eventTypeId`, `date`, `capacity`, `hours`, `status`, `description` |
| `EventType` | `id`, `name` |
| `EventRegistration` | `id`, `eventId`, `attendeeName`, `attendeeEmail`, `ticketRef`, `checkedIn`, `volunteerId`, `skillId` |
| `Beneficiary` | `id`, `name`, `phone`, `householdSize`, `needTypeId`, `status`, `notes`, `impactScore` |
| `NeedType` | `id`, `name` |
| `Distribution` | `id`, `beneficiaryId`, `donationId`, `itemDescription`, `quantity`, `distributionDate`, `notes` |
| `VolunteerEventAssignment` | `id`, `volunteerId`, `eventId`, `skillId`, `workDate`, `hours` |
| `AuditLog` | `id`, `timestamp`, `pattern`, `module`, `category`, `recipient`, `summary`, `details` |

> Java nested enums are shown as top-level names for readability: `Donor.Type` → `DonorType`, `Event.Status` → `EventStatus`, `Beneficiary.Status` → `BeneficiaryStatus`.

```mermaid
classDiagram
direction LR

class Donor {
    -long id
    -String name
    -DonorType type
    -String email
    -String phone
    -boolean active
}

class DonorType {
    <<enumeration>>
    INDIVIDUAL
    ORGANIZATION
}

class Volunteer {
    -int id
    -String name
    -String email
    -String phone
    -boolean available
}

class Skill {
    -int id
    -String name
}

class Event {
    -long id
    -String title
    -int eventTypeId
    -LocalDate date
    -int capacity
    -int hours
    -EventStatus status
    -String description
}

class EventStatus {
    <<enumeration>>
    DRAFT
    OPEN
    CLOSED
}

class EventType {
    -int id
    -String name
}

class EventRegistration {
    -long id
    -long eventId
    -String attendeeName
    -String attendeeEmail
    -String ticketRef
    -boolean checkedIn
    -Integer volunteerId
    -Integer skillId
}

class Beneficiary {
    -long id
    -String name
    -String phone
    -int householdSize
    -int needTypeId
    -BeneficiaryStatus status
    -String notes
    -int impactScore
}

class BeneficiaryStatus {
    <<enumeration>>
    ACTIVE
    CLOSED
}

class NeedType {
    -int id
    -String name
}

class Distribution {
    -long id
    -long beneficiaryId
    -Long donationId
    -String itemDescription
    -int quantity
    -LocalDate distributionDate
    -String notes
}

class VolunteerEventAssignment {
    -int id
    -int volunteerId
    -int eventId
    -int skillId
    -LocalDate workDate
    -int hours
}

class AuditLog {
    -long id
    -LocalDateTime timestamp
    -String pattern
    -String module
    -String category
    -String recipient
    -String summary
    -String details
}

class Donation {
    <<abstract>>
    -long id
    -long donorId
    -DonationType type
    -LocalDate donationDate
    -DonationStatus status
}

class User {
    -long id
    -String username
    -Long volunteerId
}

Donor "1" --> "*" Donation : makes
Donor --> DonorType
Event --> EventStatus
Event --> EventType : eventTypeId
Event "1" --> "*" EventRegistration : has
Volunteer "1" --> "*" EventRegistration : volunteers
Skill "1" --> "*" EventRegistration : uses
Volunteer "*" -- "*" Skill : volunteer_skills
Volunteer "1" --> "*" VolunteerEventAssignment
Event "1" --> "*" VolunteerEventAssignment
Skill "1" --> "*" VolunteerEventAssignment
NeedType "1" --> "*" Beneficiary
Beneficiary --> BeneficiaryStatus
Beneficiary "1" --> "*" Distribution
Donation "0..1" --> "*" Distribution : funds
User "0..1" --> "0..1" Volunteer : volunteerId
```

**Design notes**

- `Donation` is abstract in code. The `difference.md` claim that it is concrete is stale.
- `Distribution.donationId` is nullable: a distribution can be recorded without linking it to a specific donation.
- `VolunteerEventAssignment` is the read model for `volunteer_hours`; it carries `eventTitle` and `skillName` for display, which are not persisted on the row itself.
- `Event.Status` remains the persistence enum. The State pattern (Module 4) adds transient behaviour objects; it does **not** replace the column.

---

## Module 2 — Donation

**Package:** `com.resala.donation`
**Patterns:** Factory (`DonationFactory`), Decorator (`Receipt` family), Observer subject (`DonationService implements DonationSubject`)

| Class | Responsibility |
|---|---|
| `Donation` | Abstract base: donor, type, date, reference, status |
| `OnlineDonation` | Money donation with `amountMinor` |
| `CheckDonation` | Money donation with check reference |
| `InKindDonation` | Item description, quantity, estimated value |
| `DonationFactory` | Validates a `DonationRequest` and creates the right subclass |
| `DonationRequest` | Input DTO for create/update |
| `DonationFilter` | Query filter: donor, type, date range |
| `Receipt` | `render()` contract |
| `BasicReceipt` | Base receipt for a donation + donor |
| `ReceiptDecorator` | Abstract wrapper |
| `TaxReceiptDecorator` | Adds tax wording for money donations |
| `ThankYouReceiptDecorator` | Adds thank-you wording |
| `DonationService` | Donor/donation persistence, receipts, statements, observer subject |
| `DonationController` | Controller boundary |
| `DonationPaymentSettlement` | Bridges a paid `Payment` into a recorded donation |

### 2A — Donation model and creation

```mermaid
classDiagram
direction LR

class Donation {
    <<abstract>>
    -long id
    -long donorId
    -DonationType type
    -LocalDate donationDate
    -String notes
    -String referenceNumber
    -DonationStatus status
    +getAmountMinor() long
    +getItemDescription() String
    +getQuantity() Integer
    +getEstimatedValueMinor() Long
}

class OnlineDonation {
    +getAmountMinor() long
}

class CheckDonation {
    +getAmountMinor() long
}

class InKindDonation {
    -String itemDescription
    -Integer quantity
    -Long estimatedValueMinor
    +getItemDescription() String
    +getQuantity() Integer
    +getEstimatedValueMinor() Long
}

class DonationType {
    <<enumeration>>
    ONLINE
    CHECK
    IN_KIND
}

class DonationStatus {
    <<enumeration>>
    PENDING
    COMPLETED
    CANCELLED
    REFUNDED
    FAILED
}

class DonationRequest {
    <<record>>
    +long donorId
    +DonationType type
    +Long amountMinor
    +String itemDescription
    +Integer quantity
    +Long estimatedValueMinor
    +String referenceNumber
    +LocalDate donationDate
    +String notes
}

class DonationFilter {
    <<record>>
    +Long donorId
    +DonationType type
    +LocalDate from
    +LocalDate to
}

class DonationFactory {
    +create(DonationRequest request) Donation
}

Donation <|-- OnlineDonation
Donation <|-- CheckDonation
Donation <|-- InKindDonation
Donation --> DonationType
Donation --> DonationStatus
DonationFactory ..> Donation : creates
DonationFactory ..> DonationRequest : validates
```

### 2B — Receipts (Decorator)

```mermaid
classDiagram
direction LR

class Receipt {
    <<interface>>
    +render() String
}

class BasicReceipt {
    -Donation donation
    -Donor donor
    +render() String
}

class ReceiptDecorator {
    <<abstract>>
    #Receipt receipt
    +render() String
}

class TaxReceiptDecorator {
    +render() String
}

class ThankYouReceiptDecorator {
    +render() String
}

class Donation {
    <<abstract>>
}

class Donor

Receipt <|.. BasicReceipt
Receipt <|.. ReceiptDecorator
ReceiptDecorator <|-- TaxReceiptDecorator
ReceiptDecorator <|-- ThankYouReceiptDecorator
ReceiptDecorator o-- Receipt : wraps
BasicReceipt --> Donation
BasicReceipt --> Donor
```

### 2C — Donation service and settlement

```mermaid
classDiagram
direction LR

class DonationService {
    -Connection conn
    -List~DonationObserver~ observers
    +record(DonationRequest request) Donation
    +recordConfirmed(DonationRequest request) Donation
    +saveDonor(Donor donor) Donor
    +findActiveDonors(String query) List~Donor~
    +findDonations(DonationFilter filter) List~Donation~
    +getDonation(long id) Donation
    +getDonor(long id) Donor
    +archiveDonor(long id) void
    +updateDonation(DonationRequest request, long donationId) Donation
    +deleteDonation(long id) void
    +yearlyStatement(long donorId, int year) String
    +receipt(long donationId) String
    +addObserver(DonationObserver observer) void
    +removeObserver(DonationObserver observer) void
    +notifyRecorded(Donation donation, Donor donor) void
}

class DonationController {
    -DonationService service
    +saveDonor(Donor donor) Donor
    +archiveDonor(long id) void
    +deleteDonation(long id) void
    +updateDonation(DonationRequest request, long donationId) Donation
    +getDonor(long id) Donor
    +findDonors(String query) List~Donor~
    +recordDonation(DonationRequest request) Donation
    +findDonations(DonationFilter filter) List~Donation~
    +receipt(long donationId) String
    +yearlyStatement(long donorId, int year) String
}

class DonationPaymentSettlement {
    -DonationService donations
    +referenceType() String
    +settle(Payment payment) long
    +afterCommit(Payment payment, long recordId) void
}

class DonationSubject {
    <<interface>>
    +addObserver(DonationObserver observer) void
    +removeObserver(DonationObserver observer) void
}

class DonationObserver {
    <<interface>>
    +onDonationRecorded(Donation donation, Donor donor) void
}

class PaymentSettlement {
    <<interface>>
    +referenceType() String
    +settle(Payment payment) long
    +afterCommit(Payment payment, long recordId) void
}

class Donation {
    <<abstract>>
}

class Donor
class DonationRequest {
    <<record>>
}
class DonationFilter {
    <<record>>
}

DonationService ..|> DonationSubject
DonationService ..> Donation : persists
DonationService ..> Donor : manages
DonationService ..> DonationRequest : accepts
DonationService ..> DonationFilter : filters
DonationController --> DonationService
DonationPaymentSettlement --> DonationService : records donation
DonationPaymentSettlement ..|> PaymentSettlement
DonationSubject ..> DonationObserver : notifies
```

**Design notes**

- `DonationService` is the Observer **subject**. It depends on `DonationObserver` and is registered by the composition root (`Main` / `GuiMain` / `AppShell`). The observer contracts live in `notification/` (Module 7).
- `DonationPaymentSettlement` is the only place where payment settlement enters the donation module. `PaymentService` knows only the `PaymentSettlement` interface, so `payment/` does not depend on `donation/`.
- `DonationService` takes three `Connection` parameters in the current code. That is an implementation detail; the design only requires one connection. Do not add new constructors with three connections.

---

## Module 3 — Payment

**Package:** `com.resala.payment`
**Patterns:** Strategy (`PaymentMethod`), Adapter (`FakePaymentGatewayAdapter`), enum State (`PaymentStatus`), DTO records

| Class | Responsibility |
|---|---|
| `Payment` | Payment aggregate; status transitions and invariants |
| `PaymentService` | Idempotent pay flow, persistence, settlement orchestration |
| `PaymentGateway` | Gateway contract |
| `FakePaymentGatewayAdapter` | Adapts `FakePaymentProvider` to `PaymentGateway` |
| `FakePaymentProvider` | Mock third-party provider |
| `PaymentMethod` | Fee, validation, tokenization contract |
| `CashPaymentMethod` | 0% fee, no token |
| `CardPaymentMethod` | 2.75% fee, card token |
| `WalletPaymentMethod` | 1.5% fee, wallet token |
| `PaymentMethods` | Factory lookup by code |
| `PaymentRequest` | Pay-flow input |
| `PaymentCommand` | Gateway payload DTO — **not** GoF Command |
| `PaymentOutcome` | Pay-flow result |
| `GatewayResult` | Gateway response |
| `PaymentStatus` | `PENDING` / `PAID` / `FAILED`; transition guard |
| `PaymentError` | Error taxonomy |
| `PaymentException` | Checked-by-caller runtime error |
| `PaymentSettlement` | Contract for turning a paid payment into a domain record |
| `PaymentInstrument` | Marker for tokenizable instruments |
| `CardDetails` | Card data |
| `WalletDetails` | Wallet data |
| `TransactionManager` | Commit/rollback boundary (Module 0A) |

### 3A — Payment aggregate and result types

```mermaid
classDiagram
direction LR

class Payment {
    -long id
    -String payerType
    -long payerId
    -long amountMinor
    -long feeMinor
    -String currency
    -String paymentMethodCode
    -String idempotencyKey
    -PaymentStatus status
    -String referenceType
    -Long referenceId
    -PaymentError failureReason
    -String failureMessage
    -String notes
    -Instant createdAt
    -Instant updatedAt
    -Instant paidAt
    +createPending(String payerType, long payerId, long amountMinor, String currency, PaymentMethod method, String idempotencyKey, String notes) Payment
    +restore(...) Payment
    +markPaid(String referenceType, long referenceId) void
    +attachReference(String referenceType, long referenceId) void
    +markFailed(PaymentError reason, String message) void
    +isPaid() boolean
}

class PaymentStatus {
    <<enumeration>>
    PENDING
    PAID
    FAILED
    +validate(Payment payment) void
    +canTransitionTo(PaymentStatus next) boolean
}

class PaymentError {
    <<enumeration>>
    INVALID_AMOUNT
    INVALID_CURRENCY
    IDEMPOTENCY_CONFLICT
    INVALID_STATE
    AMOUNT_MISMATCH
    PERSISTENCE_FAILURE
    PROVIDER_DECLINED
    PROVIDER_TIMEOUT
    PROVIDER_UNAVAILABLE
}

class PaymentException {
    -PaymentError error
    -Long paymentId
    +error() PaymentError
    +paymentId() Long
}

class PaymentRequest {
    <<record>>
    +String idempotencyKey
    +String payerType
    +long payerId
    +long amountMinor
    +String currency
    +PaymentMethod paymentMethod
    +String paymentToken
    +String description
    +String notes
}

class PaymentCommand {
    <<record>>
    +String idempotencyKey
    +long amountMinor
    +String currency
    +PaymentMethod paymentMethod
    +String token
    +String description
}

class PaymentOutcome {
    <<record>>
    +long paymentId
    +PaymentStatus status
    +Long referenceId
    +String message
    +PaymentError error
    +isPaid() boolean
    +canRetry() boolean
}

class GatewayResult {
    <<record>>
    +boolean approved
    +long amountMinor
    +String currency
    +String message
    +PaymentError failureReason
}

Payment --> PaymentStatus
Payment --> PaymentError
PaymentStatus ..> Payment : validates
PaymentException --> PaymentError
PaymentOutcome --> PaymentStatus
PaymentOutcome --> PaymentError
GatewayResult --> PaymentError
PaymentRequest ..> PaymentCommand : maps to
```

### 3B — Payment methods (Strategy)

```mermaid
classDiagram
direction LR

class PaymentMethod {
    <<interface>>
    +code() String
    +displayName() String
    +feeRate() double
    +validate(PaymentCommand command) void
    +requiresToken() boolean
    +tokenize(PaymentInstrument instrument) String
}

class CashPaymentMethod {
    +feeRate() double
}

class CardPaymentMethod {
    +feeRate() double
    +requiresToken() boolean
    +tokenize(PaymentInstrument instrument) String
}

class WalletPaymentMethod {
    +feeRate() double
    +requiresToken() boolean
    +tokenize(PaymentInstrument instrument) String
}

class PaymentMethods {
    +fromCode(String code) PaymentMethod
    +all() List~PaymentMethod~
}

class PaymentInstrument {
    <<interface>>
}

class CardDetails {
    <<record>>
    +String holder
    +String number
    +String expiry
    +String cvv
    +last4() String
}

class WalletDetails {
    <<record>>
    +String phone
    +digits() String
    +last4() String
}

class PaymentCommand {
    <<record>>
}

PaymentMethod <|.. CashPaymentMethod
PaymentMethod <|.. CardPaymentMethod
PaymentMethod <|.. WalletPaymentMethod
PaymentMethod ..> PaymentCommand : validates
PaymentMethod ..> PaymentInstrument : tokenizes
PaymentInstrument <|.. CardDetails
PaymentInstrument <|.. WalletDetails
PaymentMethods ..> PaymentMethod : creates/returns
CardPaymentMethod ..> CardDetails : casts
WalletPaymentMethod ..> WalletDetails : casts
```

### 3C — Payment flow (Adapter + Service + Settlement)

```mermaid
classDiagram
direction LR

class PaymentService {
    -Connection conn
    -PaymentGateway gateway
    -TransactionManager tx
    -PaymentSettlement settlement
    +pay(PaymentRequest request) PaymentOutcome
    +get(long paymentId) Payment
    +listPayments() List~Payment~
    +availableMethods() List~PaymentMethod~
}

class PaymentGateway {
    <<interface>>
    +getAvailableMethods() List~PaymentMethod~
    +charge(PaymentCommand command) GatewayResult
}

class FakePaymentGatewayAdapter {
    -FakePaymentProvider provider
    +getAvailableMethods() List~PaymentMethod~
    +charge(PaymentCommand command) GatewayResult
}

class FakePaymentProvider {
    -List~PaymentMethod~ availableMethods
    -Map~String,ProviderTxn~ byKey
    +availableMethods() List~PaymentMethod~
    +makePayment(String idempotencyKey, long cents, PaymentMethod method, String currency, String token) ProviderTxn
}

class PaymentSettlement {
    <<interface>>
    +referenceType() String
    +settle(Payment payment) long
    +afterCommit(Payment payment, long recordId) void
}

class DonationPaymentSettlement {
    -DonationService donations
    +referenceType() String
    +settle(Payment payment) long
    +afterCommit(Payment payment, long recordId) void
}

class TransactionManager {
    -Connection connection
    +inTransaction(Supplier~T~ work) T
}

class Payment
class PaymentRequest {
    <<record>>
}
class PaymentCommand {
    <<record>>
}
class PaymentOutcome {
    <<record>>
}
class PaymentMethod {
    <<interface>>
}
class DonationService

PaymentService --> PaymentGateway
PaymentService --> TransactionManager
PaymentService --> PaymentSettlement
PaymentService --> Payment : creates/manages
PaymentService ..> PaymentRequest : accepts
PaymentService ..> PaymentCommand : builds
PaymentService ..> PaymentOutcome : returns
PaymentGateway <|.. FakePaymentGatewayAdapter
FakePaymentGatewayAdapter --> FakePaymentProvider : adapts
FakePaymentProvider ..> PaymentMethod : returns
PaymentSettlement <|.. DonationPaymentSettlement
DonationPaymentSettlement --> DonationService : settles into donation
```

**Design notes**

- `PaymentStatus` is an enum with per-constant `validate(Payment)` and a single `canTransitionTo(next)` guard. That is the State pattern in its lightweight form; no separate state classes are needed.
- `PaymentCommand` is deliberately **not** renamed. It is a gateway DTO. The GoF Command hierarchy is Module 0B.
- `CardDetails` and `WalletDetails` both implement `PaymentInstrument`; the concrete `PaymentMethod` casts to the one it accepts.
- `FakePaymentProvider` is the only class that simulates a third party. `FakePaymentGatewayAdapter` is the only adapter; do not add a second gateway adapter.

---

## Module 4 — Event

**Package:** `com.resala.event`
**Patterns:** Observer subject (`EventService implements EventSubject`), State (`EventState` + concrete states)
**Workstream:** B

| Class | Responsibility |
|---|---|
| `EventService` | Event CRUD, lifecycle, registration, check-in, reports |
| `EventTypeService` | Event-type lookup CRUD |
| `EventController` | Controller boundary; also credits volunteer hours after check-in |
| `EventRequest` | Create/update DTO |
| `EventError` | Error codes |
| `EventException` | Runtime exception carrying an `EventError` |
| `EventRegistration` | Attendee/volunteer registration model |
| `EventState` | Transition contract |
| `DraftState` | Can open/update/delete; cannot close |
| `OpenState` | Can close/update; cannot delete |
| `ClosedState` | Final; limited update |
| `EventStates` | `forStatus(Event.Status)` factory |

```mermaid
classDiagram
direction LR

class EventService {
    -Connection conn
    -List~EventObserver~ observers
    +create(EventRequest request) Event
    +update(long id, EventRequest request) Event
    +delete(long id) void
    +open(long id) Event
    +close(long id) Event
    +register(long eventId, String attendeeName, String attendeeEmail) EventRegistration
    +sendReminder(long id) void
    +checkIn(long registrationId) void
    +getRegistration(long id) EventRegistration
    +findAll() List~Event~
    +getEvent(long id) Event
    +getRegistrations(long eventId) List~EventRegistration~
    +attendanceReport(long eventId) String
    +addObserver(EventObserver observer) void
    +removeObserver(EventObserver observer) void
    +restoreStatus(long eventId, Event.Status status) void
}

class EventState {
    <<interface>>
    +status() Event.Status
    +open(Event event) void
    +close(Event event) void
    +delete(Event event) void
    +update(Event event, EventRequest request) void
}

class DraftState {
    +status() Event.Status
    +open(Event event) void
    +close(Event event) void
    +delete(Event event) void
    +update(Event event, EventRequest request) void
}

class OpenState {
    +status() Event.Status
    +open(Event event) void
    +close(Event event) void
    +delete(Event event) void
    +update(Event event, EventRequest request) void
}

class ClosedState {
    +status() Event.Status
    +open(Event event) void
    +close(Event event) void
    +delete(Event event) void
    +update(Event event, EventRequest request) void
}

class EventStates {
    +forStatus(Event.Status status) EventState
}

class EventTypeService {
    -Connection conn
    +findAll() List~EventType~
    +getById(int id) EventType
    +create(String name) EventType
    +rename(int id, String newName) EventType
    +delete(int id) void
}

class EventController {
    -EventService service
    -EventTypeService eventTypeService
    -VolunteerService volunteerService
    +create(EventRequest request) Event
    +update(long id, EventRequest request) Event
    +delete(long id) void
    +open(long id) Event
    +close(long id) Event
    +listEvents() List~Event~
    +getEvent(long id) Event
    +register(long eventId, String name, String email) EventRegistration
    +checkIn(long registrationId) void
    +attendanceReport(long eventId) String
    +sendReminder(long eventId) void
    +getRegistrations(long eventId) List~EventRegistration~
}

class EventError {
    <<enumeration>>
    TITLE_REQUIRED
    DATE_REQUIRED
    INVALID_EVENT_TYPE
    INVALID_CAPACITY
    ATTENDEE_NAME_REQUIRED
    INVALID_HOURS
    EVENT_NOT_FOUND
    REGISTRATION_NOT_FOUND
    EVENT_ALREADY_OPEN
    EVENT_NOT_OPEN
    DELETE_NON_DRAFT
    CAPACITY_BELOW_REGISTERED
    EVENT_FULL
    REGISTRATION_CLOSED
    EVENT_CLOSED_FINAL
    PERSISTENCE_FAILURE
}

class EventException {
    -EventError error
    +error() EventError
    +code() String
    +retryable() boolean
}

class EventRequest {
    <<record>>
    +String title
    +int eventTypeId
    +LocalDate date
    +int capacity
    +int hours
    +String description
}

EventState <|.. DraftState
EventState <|.. OpenState
EventState <|.. ClosedState
EventStates ..> EventState : resolves
EventService --> EventStates : resolves state
EventService --> EventState : delegates transitions
EventService ..> Event : manages
EventService ..> EventRequest : accepts
EventService ..> EventException : throws
EventException --> EventError
EventController --> EventService
EventController --> EventTypeService
EventController --> VolunteerService : credits hours
EventService ..|> EventSubject
```

**Design notes**

- Keep the 3-state model (`DRAFT → OPEN → CLOSED`). The 4-state variant (`ONGOING`, `COMPLETED`) would require a SQLite `CHECK` migration and is explicitly optional (`changes.md` D3).
- `EventService` keeps `Event.Status` for persistence; the `EventState` objects are resolved per call. Do not add a persistent `state` column.
- `EventService.restoreStatus(...)` is the narrow undo hook required by `OpenEventCommand` / `CloseEventCommand`. Without it, undo cannot restore `DRAFT` after opening; the commands would only be “inverse transitions”, which is weaker than true undo.
- `EventController.checkIn(...)` currently calls `VolunteerService.creditVolunteerHours(...)`. That cross-module call is intentional: event attendance is what triggers hour credit. Do not move it into `EventService`.
- `EventNotificationObserver` lives in `notification/` and is registered on `EventService`. The observer contract is in Module 7.

---

## Module 5 — Volunteer

**Package:** `com.resala.volunteer`
**Patterns:** none beyond MVC — explicitly **no Iterator**
**Workstream:** C adds `AssignVolunteerCommand` (Module 0B), not an iterator.

| Class | Responsibility |
|---|---|
| `VolunteerService` | Volunteer/skill CRUD, assignments, hour credit, summaries, certificates |
| `VolunteerController` | Controller boundary |
| `CertificateGenerator` | Renders a certificate at ≥ 20 hours |
| `VolunteerSummary` | Total and per-event hours |
| `Volunteer` | Model (Module 1) |
| `Skill` | Model (Module 1) |
| `VolunteerEventAssignment` | Model (Module 1) |

```mermaid
classDiagram
direction LR

class VolunteerService {
    -Connection conn
    -CertificateGenerator certificateGenerator
    +create(Volunteer request) Volunteer
    +update(int id, Volunteer request) Volunteer
    +delete(int id) void
    +setAvailability(int id, boolean available) void
    +listVolunteers() List~Volunteer~
    +getVolunteer(int id) Volunteer
    +listSkills() List~Skill~
    +getSkill(int skillId) Skill
    +createSkill(String name) Skill
    +renameSkill(int skillId, String newName) Skill
    +deleteSkill(int skillId) void
    +getVolunteerSkills(int volunteerId) List~Skill~
    +addSkill(int volunteerId, int skillId) void
    +removeSkill(int volunteerId, int skillId) void
    +searchBySkill(int skillId) List~Volunteer~
    +listEvents() List~Event~
    +listOpenEvents() List~Event~
    +assign(int volunteerId, int eventId, int skillId) VolunteerEventAssignment
    +getAssignment(int assignmentId) VolunteerEventAssignment
    +listAssignments(int volunteerId) List~VolunteerEventAssignment~
    +getEventRegistration(int volunteerId, long eventId) Optional~EventRegistration~
    +creditVolunteerHours(Event event, int volunteerId) int
    +summary(int volunteerId) VolunteerSummary
    +certificate(int volunteerId) String
    +unassign(int assignmentId) void
}

class CertificateGenerator {
    +REQUIRED_HOURS double
    +generate(Volunteer volunteer, VolunteerSummary summary) String
}

class VolunteerSummary {
    -double totalHours
    -Map~String,Double~ hoursByEvent
    +getTotalHours() double
    +getHoursByEvent() Map~String,Double~
}

class VolunteerController {
    -VolunteerService service
    +create(Volunteer request) Volunteer
    +update(int id, Volunteer request) Volunteer
    +delete(int id) void
    +setAvailability(int id, boolean available) void
    +listVolunteers() List~Volunteer~
    +getVolunteer(int id) Volunteer
    +listSkills() List~Skill~
    +getSkill(int skillId) Skill
    +createSkill(String name) Skill
    +renameSkill(int skillId, String newName) Skill
    +deleteSkill(int skillId) void
    +getVolunteerSkills(int volunteerId) List~Skill~
    +addSkill(int volunteerId, int skillId) void
    +removeSkill(int volunteerId, int skillId) void
    +searchBySkill(int skillId) List~Volunteer~
    +listEvents() List~Event~
    +listOpenEvents() List~Event~
    +assign(int volunteerId, int eventId, int skillId) VolunteerEventAssignment
    +getEventRegistration(int volunteerId, long eventId) Optional~EventRegistration~
    +listAssignments(int volunteerId) List~VolunteerEventAssignment~
    +summary(int volunteerId) VolunteerSummary
    +certificate(int volunteerId) String
}

class Volunteer
class Skill
class Event
class EventRegistration
class VolunteerEventAssignment

VolunteerService --> CertificateGenerator
VolunteerService ..> VolunteerSummary : builds
VolunteerService ..> Volunteer : manages
VolunteerService ..> Skill : manages
VolunteerService ..> Event : reads
VolunteerService ..> EventRegistration : reads
VolunteerService ..> VolunteerEventAssignment : manages
VolunteerController --> VolunteerService
AssignVolunteerCommand --> VolunteerService : executes/unassigns
```

**Design notes**

- No `VolunteerIterator`, `VolunteerCollection`, or `SkillFilterIterator`. `searchBySkill(int)` is a SQL query; filtering is not a design pattern here.
- `VolunteerService.assign(...)` validates availability, skill, event status, and date. `AssignVolunteerCommand` wraps it for undo.
- `VolunteerService.unassign(int assignmentId)` is a new narrow hook for command undo. It must also remove the linked `event_registrations` row if the assignment created one.
- `CertificateGenerator` is a pure helper; it is not a service and has no database dependency.

---

## Module 6 — Beneficiary

**Package:** `com.resala.beneficiary` (+ `beneficiary.policy`)
**Patterns:** Strategy (`DistributionPolicy`), Facade (`AidDistributionFacade`)
**Workstream:** D

| Class | Responsibility |
|---|---|
| `BeneficiaryService` | Beneficiary/need-type CRUD, distribution recording, policy preview/execution |
| `DistributionPolicy` | Allocation contract |
| `ByNeedDistributionPolicy` | Proportional to household size |
| `EqualDistributionPolicy` | Even split |
| `FifoDistributionPolicy` | First-registered first-served with quota |
| `BeneficiaryController` | Controller boundary |
| `Distribution` | Distribution model (Module 1) |
| `AidDistributionFacade` | One entry point for preview/distribute/record/history |

```mermaid
classDiagram
direction LR

class BeneficiaryService {
    -Connection conn
    -DistributionPolicy distributionPolicy
    -activeBeneficiaries(int needTypeId) List~Beneficiary~
    +add(Beneficiary beneficiary) Beneficiary
    +update(Beneficiary beneficiary) Beneficiary
    +findAll() List~Beneficiary~
    +findById(long id) Beneficiary
    +getBeneficiary(long id) Beneficiary
    +delete(long id) void
    +setImpactScore(long beneficiaryId, int score) void
    +listNeedTypes() List~NeedType~
    +getNeedType(int id) NeedType
    +addNeedType(String name) NeedType
    +updateNeedType(int id, String name) NeedType
    +deleteNeedType(int id) void
    +recordDistribution(long beneficiaryId, Long donationId, String itemDescription, int quantity, LocalDate distributionDate, String notes) Distribution
    +getDistributionHistory(long beneficiaryId) List~Distribution~
    +previewDistribution(int totalItems) Map~Beneficiary,Integer~
    +previewDistribution(int needTypeId, int totalItems) Map~Beneficiary,Integer~
    +distributeByPolicy(String itemDescription, int totalItems, Long donationId, LocalDate distributionDate, String notes) List~Distribution~
    +distributeByPolicy(int needTypeId, String itemDescription, int totalItems, Long donationId, LocalDate distributionDate, String notes) List~Distribution~
    +setDistributionPolicy(DistributionPolicy policy) void
    +getDistributionPolicy() DistributionPolicy
}

class DistributionPolicy {
    <<interface>>
    +allocate(List~Beneficiary~ candidates, int totalItems) Map~Beneficiary,Integer~
    +getName() String
}

class ByNeedDistributionPolicy {
    +allocate(List~Beneficiary~ candidates, int totalItems) Map~Beneficiary,Integer~
    +getName() String
}

class EqualDistributionPolicy {
    +allocate(List~Beneficiary~ candidates, int totalItems) Map~Beneficiary,Integer~
    +getName() String
}

class FifoDistributionPolicy {
    -int quotaPerBeneficiary
    +allocate(List~Beneficiary~ candidates, int totalItems) Map~Beneficiary,Integer~
    +getName() String
}

class AidDistributionFacade {
    -BeneficiaryService beneficiaries
    -Notifier notifier
    +previewDistribution(int needTypeId, int itemCount) Map~Beneficiary,Integer~
    +distributeByPolicy(int needTypeId, String itemDescription, int itemCount, Long donationId, LocalDate date, String notes) List~Distribution~
    +recordDistribution(long beneficiaryId, Long donationId, String itemDescription, int quantity, LocalDate date, String notes) Distribution
    +history(long beneficiaryId) List~Distribution~
}

class BeneficiaryController {
    -BeneficiaryService service
    -AidDistributionFacade facade
    +add(Beneficiary beneficiary) Beneficiary
    +update(Beneficiary beneficiary) Beneficiary
    +getBeneficiary(long id) Beneficiary
    +listBeneficiaries() List~Beneficiary~
    +delete(long id) void
    +recordDistribution(long beneficiaryId, Long donationId, String itemDescription, int quantity, LocalDate date, String notes) Distribution
    +getDistributionHistory(long beneficiaryId) List~Distribution~
    +setDistributionPolicy(DistributionPolicy policy) void
    +getDistributionPolicy() DistributionPolicy
    +previewDistribution(int totalItems) Map~Beneficiary,Integer~
    +previewDistribution(int needTypeId, int totalItems) Map~Beneficiary,Integer~
    +distributeByPolicy(String itemDescription, int totalItems, Long donationId, LocalDate date, String notes) List~Distribution~
    +distributeByPolicy(int needTypeId, String itemDescription, int totalItems, Long donationId, LocalDate date, String notes) List~Distribution~
    +listNeedTypes() List~NeedType~
    +getNeedType(int id) NeedType
    +addNeedType(String name) NeedType
    +updateNeedType(int id, String name) NeedType
    +deleteNeedType(int id) void
    +setImpactScore(long beneficiaryId, int score) void
}

class Beneficiary
class NeedType
class Distribution
class Notifier

DistributionPolicy <|.. ByNeedDistributionPolicy
DistributionPolicy <|.. EqualDistributionPolicy
DistributionPolicy <|.. FifoDistributionPolicy
BeneficiaryService o-- DistributionPolicy : active policy
BeneficiaryService ..> Beneficiary : manages
BeneficiaryService ..> NeedType : manages
BeneficiaryService ..> Distribution : records
AidDistributionFacade --> BeneficiaryService : delegates
AidDistributionFacade ..> DistributionPolicy : uses active policy
AidDistributionFacade --> Notifier : notifies after distribution
BeneficiaryController --> BeneficiaryService : CRUD
BeneficiaryController --> AidDistributionFacade : distribution

class Notifier {
    +send(String recipient, String subject, String body) void
}
```

**Design notes**

- `AidDistributionFacade` replaces the proposed `NonProfitFacade`. It is a **specific** facade for aid distribution, not a god object for the whole app.
- `BeneficiaryService` remains the owner of the active `DistributionPolicy`. The facade must not duplicate the policy logic; it calls `previewDistribution` / `distributeByPolicy`.
- `BeneficiaryController` keeps direct `BeneficiaryService` calls for CRUD and routes distribution calls through the facade. This is the intended split.
- `AidDistributionFacade` sends notifications through `Notifier` after a distribution. Do not inject the facade into the notification module; the dependency points one way.
- `needTypeId` filtering is explicit: `BeneficiaryService.previewDistribution(needTypeId, totalItems)` and `distributeByPolicy(needTypeId, ...)` use the private `activeBeneficiaries(needTypeId)` helper. `needTypeId <= 0` means **all** active beneficiaries. The existing single-argument overloads delegate with `0`, so current GUI/console call sites keep working.
- `BeneficiaryController` keeps both overloads: the old signatures delegate to the facade with `needTypeId = 0`, and the new signatures pass the selected need type through. This preserves existing callers while enabling targeted distribution.

---

## Module 7 — Notification

**Package:** `com.resala.notification`
**Patterns:** Strategy (`NotificationStrategy`), Adapter (`SocialMediaAdapter`), Observer (`DonationSubject` / `EventSubject`)
**Workstream:** E

| Class | Responsibility |
|---|---|
| `NotificationStrategy` | Delivery contract |
| `EmailStrategy` | Mock email |
| `SmsStrategy` | Mock SMS |
| `SocialMediaAdapter` | Adapts `ExternalSocialApi` to `NotificationStrategy` |
| `ExternalSocialApi` | Mock third-party social API |
| `Notifier` | Holds the active strategy; sends and audits |
| `DonationSubject` | Observer registration for donations |
| `DonationObserver` | Donation callback |
| `ThankYouNotificationObserver` | Sends donor thank-you messages |
| `EventSubject` | Observer registration for events |
| `EventObserver` | Event callback |
| `EventNotificationObserver` | Sends attendee updates |
| `FeedObserver` | Writes donation/event events to the GUI feed |

> `SocialStrategy` is **removed**. `SocialMediaAdapter` is the only social channel.

### 7A — Channels (Strategy + Adapter)

```mermaid
classDiagram
direction LR

class NotificationStrategy {
    <<interface>>
    +send(String recipient, String subject, String body) void
}

class EmailStrategy {
    +send(String recipient, String subject, String body) void
}

class SmsStrategy {
    +send(String recipient, String subject, String body) void
}

class ExternalSocialApi {
    +post(String handle, String message) void
}

class SocialMediaAdapter {
    -ExternalSocialApi socialApi
    +send(String recipient, String subject, String body) void
}

class Notifier {
    -NotificationStrategy strategy
    +setStrategy(NotificationStrategy strategy) void
    +send(String recipient, String subject, String body) void
}

NotificationStrategy <|.. EmailStrategy
NotificationStrategy <|.. SmsStrategy
NotificationStrategy <|.. SocialMediaAdapter
SocialMediaAdapter --> ExternalSocialApi : adapts
Notifier o-- NotificationStrategy : active channel
```

### 7B — Observer contracts and observers

```mermaid
classDiagram
direction LR

class DonationSubject {
    <<interface>>
    +addObserver(DonationObserver observer) void
    +removeObserver(DonationObserver observer) void
}

class DonationObserver {
    <<interface>>
    +onDonationRecorded(Donation donation, Donor donor) void
}

class EventSubject {
    <<interface>>
    +addObserver(EventObserver observer) void
    +removeObserver(EventObserver observer) void
}

class EventObserver {
    <<interface>>
    +onEventUpdated(Event event, String message) void
}

class ThankYouNotificationObserver {
    -Notifier notifier
    +onDonationRecorded(Donation donation, Donor donor) void
}

class EventNotificationObserver {
    -Notifier notifier
    -Connection conn
    +onEventUpdated(Event event, String message) void
}

class FeedObserver {
    -ListView~String~ feedList
    -Label statusLabel
    +onDonationRecorded(Donation donation, Donor donor) void
    +onEventUpdated(Event event, String message) void
}

class DonationService
class EventService
class Notifier

DonationObserver <|.. ThankYouNotificationObserver
DonationObserver <|.. FeedObserver
EventObserver <|.. EventNotificationObserver
EventObserver <|.. FeedObserver
DonationService ..|> DonationSubject
EventService ..|> EventSubject
DonationSubject ..> DonationObserver : notifies
EventSubject ..> EventObserver : notifies
ThankYouNotificationObserver --> Notifier
EventNotificationObserver --> Notifier
```

**Design notes**

- `SocialMediaAdapter` formats the message as `@handle — subject: body` and delegates to `ExternalSocialApi.post(handle, message)`. It must be unit-tested with a fake API.
- `Notifier` is the Strategy **context**. It is the only class that swaps strategies at runtime.
- `FeedObserver` implements both observer contracts because the GUI feed shows both donation and event activity. It is the one class that legitimately implements two interfaces.
- `EventNotificationObserver` currently queries `event_registrations` directly. That is existing behaviour; if you want a cleaner design later, pass a `Function<Long, List<EventRegistration>>` or a small read port instead of a `Connection`. Do not block Workstream E on it.

---

## Module 8 — Presentation (MVC)

**Packages:** `com.resala.controller`, `com.resala.gui`, `com.resala.view`
**Patterns:** MVC, Abstract Factory (`UiFactory` / `ConsoleUiFactory`)
**Workstream:** A adds `LoginView`; C adds undo/redo to `AppShell`.

### 8A — Controllers and GUI composition

The GUI is composed by `AppShell`. It receives controllers and the two observer subjects, builds the views, and registers the feed observer.

```mermaid
classDiagram
direction LR

class AppShell {
    -Stage stage
    -Map~String,BaseView~ views
    -DonationController donationController
    -EventController eventController
    -VolunteerController volunteerController
    -PaymentController paymentController
    -BeneficiaryController beneficiaryController
    -Notifier notifier
    -DonationSubject donationSubject
    -EventSubject eventSubject
    -FeedObserver feedObserver
    +show() void
    +getToast() Toast
    +getConfirmDialog() ConfirmDialog
}

class Refreshable {
    <<interface>>
    +refresh() void
}

class BaseView {
    <<abstract>>
    +refresh() void
}

class DashboardView {
    +refresh() void
}

class DonationView {
    +refresh() void
}

class EventView {
    +refresh() void
}

class LoginView {
    +getRoot() VBox
}

class DonationObserver {
    <<interface>>
}

class EventObserver {
    <<interface>>
}

class DonationController
class EventController
class VolunteerController
class PaymentController
class BeneficiaryController
class AuthController

Refreshable <|.. BaseView
BaseView <|-- DashboardView
BaseView <|-- DonationView
BaseView <|-- EventView
DashboardView ..|> DonationObserver
DashboardView ..|> EventObserver
DonationView ..|> DonationObserver
EventView ..|> EventObserver
AppShell --> DonationController
AppShell --> EventController
AppShell --> VolunteerController
AppShell --> PaymentController
AppShell --> BeneficiaryController
AppShell --> AuthController
AppShell --> DonationSubject : registers FeedObserver
AppShell --> EventSubject : registers FeedObserver
AppShell --> FeedObserver : owns
AppShell --> BaseView : hosts

class DonationSubject {
    <<interface>>
    +addObserver(DonationObserver observer) void
    +removeObserver(DonationObserver observer) void
}

class EventSubject {
    <<interface>>
    +addObserver(EventObserver observer) void
    +removeObserver(EventObserver observer) void
}

class FeedObserver {
    +onDonationRecorded(Donation donation, Donor donor) void
    +onEventUpdated(Event event, String message) void
}
```

**Design notes**

- `LoginView` is the login screen. `GuiMain` shows it first; on success it builds `AppShell`. Do not add a `MainWindow` class.
- `AppShell` is the composition root for the GUI. It owns the view registry and the observer wiring, but no business rules.
- `DashboardView`, `DonationView`, and `EventView` implement observer interfaces because they refresh on domain events. The other views (`DonorView`, `VolunteerView`, `BeneficiaryView`, `PaymentView`, `LookupView`, `CommView`, `AuditLogView`) are plain `BaseView` subclasses and are intentionally omitted from this diagram.
- Undo/redo lives on `AppShell` as toolbar buttons + `Ctrl+Z` / `Ctrl+Y`; it calls `CommandHistory`.

### 8B — Console MVC and Abstract Factory

The console UI uses the same controllers and service layer. `UiFactory` is the Abstract Factory; `ConsoleUiFactory` is the current family.

```mermaid
classDiagram
direction LR

class UiFactory {
    <<interface>>
    +createDonationView(DonationController controller, PaymentController payments) DonationView
    +createEventView(EventController controller) EventView
    +createBeneficiaryView(BeneficiaryController controller) BeneficiaryView
    +createVolunteerView(VolunteerController controller) VolunteerView
}

class ConsoleUiFactory {
    -Scanner input
    +createDonationView(DonationController controller, PaymentController payments) DonationView
    +createEventView(EventController controller) EventView
    +createBeneficiaryView(BeneficiaryController controller) BeneficiaryView
    +createVolunteerView(VolunteerController controller) VolunteerView
}

class AbstractConsoleView {
    <<abstract>>
    #Scanner input
    #readLine(String prompt) String
    #readInt(String prompt) int
    #printError(String message) void
}

class DonationView {
    <<interface>>
    +start() void
}

class EventView {
    <<interface>>
    +start() void
}

class BeneficiaryView {
    <<interface>>
    +start() void
}

class VolunteerView {
    <<interface>>
    +start() void
}

class ConsoleDonationView {
    +start() void
}

class ConsoleEventView {
    +start() void
}

class ConsoleBeneficiaryView {
    +start() void
}

class ConsoleVolunteerView {
    +start() void
}

UiFactory <|.. ConsoleUiFactory
DonationView <|.. ConsoleDonationView
EventView <|.. ConsoleEventView
BeneficiaryView <|.. ConsoleBeneficiaryView
VolunteerView <|.. ConsoleVolunteerView
AbstractConsoleView <|-- ConsoleDonationView
AbstractConsoleView <|-- ConsoleEventView
AbstractConsoleView <|-- ConsoleBeneficiaryView
AbstractConsoleView <|-- ConsoleVolunteerView
ConsoleUiFactory ..> ConsoleDonationView : creates
ConsoleUiFactory ..> ConsoleEventView : creates
ConsoleUiFactory ..> ConsoleBeneficiaryView : creates
ConsoleUiFactory ..> ConsoleVolunteerView : creates
```

**Design notes**

- `UiFactory` exists so a future JavaFX factory can be added without touching controllers. Do not add a `FxUiFactory` until the GUI is actually refactored to it.
- The console view interfaces are small (`start()` only). Do not add business methods to them.
- Controllers are shared by both UI families. They never print and never read `System.in`.

---

## Cross-module dependencies

The arrows show **compile-time** dependencies that are acceptable in the design. The composition roots (`Main`, `GuiMain`, `AppShell`) wire the concrete implementations.

```mermaid
flowchart LR
    UI["gui/ + view/"] --> CTRL["controller/"]
    CTRL --> SVC["service modules"]
    SVC --> CORE["core/"]
    SVC --> MODEL["model/"]
    DON["donation/"] --> PAY["payment/"]
    DON --> NOTIF["notification/"]
    EVENT["event/"] --> NOTIF
    VOL["volunteer/"] --> EVENT
    BEN["beneficiary/"] --> NOTIF
    NOTIF --> CORE
    PAY --> CORE
    CTRL --> SESSION["core/Session"]
```

| Dependency | Why it exists | Direction rule |
|---|---|---|
| `controller/ → service modules` | Controllers translate input | Controllers never contain SQL |
| `service modules → core/` | Connection, transactions, audit, session | Services receive `Connection`; only `DatabaseManager` opens it |
| `donation/ → payment/` | `DonationPaymentSettlement implements PaymentSettlement` | `payment/` must **not** import `donation/` |
| `donation/ → notification/` | `DonationService implements DonationSubject` | Notification observes donation events |
| `event/ → notification/` | `EventService implements EventSubject` | Notification observes event updates |
| `volunteer/ → event/` | Assignments read events and registrations | Volunteer may read event data |
| `beneficiary/ → notification/` | Facade notifies after distribution | Notification never calls beneficiary |
| `notification/ → core/` | Audit logging | No UI dependency except `FeedObserver` (existing) |

**Known cycle:** `event/` ↔ `volunteer/`. `EventController` calls `VolunteerService.creditVolunteerHours(...)`, and `VolunteerService` reads `Event` / `EventRegistration`. Keep the cycle at the controller boundary if possible; do not add a new service-to-service cycle.

---

## Implementation checklist (maps to `changes.md`)

| Workstream | Classes involved | Key files | Acceptance |
|---|---|---|---|
| **A — Auth** | `User`, `Role`, `Permission`, `Session`, `AuthService`, `PasswordHasher`, `AccessDeniedException`, `AuthController`, `LoginView` | `model/`, `core/`, `controller/`, `gui/views/`, `Main`, `GuiMain`, `schema.sql` | Console + GUI require login; roles enforced; `mvn -B -q verify` green |
| **B — State** | `EventState`, `DraftState`, `OpenState`, `ClosedState`, `EventStates` | `event/state/`, `event/EventService.java` | Legal/illegal transitions covered by tests; schema unchanged |
| **C — Command** | `Command`, `CommandHistory`, `OpenEventCommand`, `CloseEventCommand`, `ArchiveDonorCommand`, `AssignVolunteerCommand` | `core/command/`, `event/command/`, `donation/command/`, `volunteer/command/`, `gui/AppShell.java` | Undo/redo works; new execute clears redo; every command audits |
| **D — Facade** | `AidDistributionFacade` | `beneficiary/`, `controller/BeneficiaryController.java` | Controller routes distribution through the facade; notifications still fire |
| **E — Adapter** | `ExternalSocialApi`, `SocialMediaAdapter`; delete `SocialStrategy` | `notification/adapter/`, `gui/views/CommView.java` | Social channel works; adapter unit-tested; no `SocialStrategy` references |
| **F — Docs** | Update stale docs | `AGENTS.md`, `README.md`, `project_requirements.md`, `project_plan.md`, `class_diagrams.md`, package READMEs | No doc claims a class that does not exist |
| **G — Diagram sync** | Update merged Mermaid | `diagrams/merged/class-diagram.mermaid` | Matches the AGENTS.md rule; images regenerated |

### Explicitly out of scope

| Not implementing | Why |
|---|---|
| `AdminServiceProxy` / `RealAdminService` | Proxy is a flagged pattern; `Session.require(...)` is enough |
| `DonationProcessor` / `StandardDonationProcessor` | Template Method is a flagged pattern; `DonationService` keeps plain methods |
| `VolunteerIterator` / `VolunteerCollection` / `SkillFilterIterator` | Iterator is a flagged pattern; SQL + `for-each` is enough |
| `NonProfitFacade` | `AidDistributionFacade` is the narrower, chosen facade |
| `SocialStrategy` | Replaced by `SocialMediaAdapter` |
| Generic `LookupItem` / `LookupController` | Lookup CRUD stays per-table |
| Empty `persistence/` package | Delete the directory |

---

## Decisions applied

These are the choices baked into the diagrams. They follow `changes.md` §3 unless noted.

| # | Decision | Applied value | Impact if changed |
|---|---|---|---|
| D1 | `User` vs `Account` | `User` | Rename model, schema, docs |
| D2 | Role values | `ADMIN`, `STAFF`, `VOLUNTEER` | Change `Role`, `Permission`, seed data |
| D3 | Event states | 3 (`DRAFT`/`OPEN`/`CLOSED`) — matches current code | 4 states require a SQLite `CHECK` migration |
| D4 | Social channel | `SocialMediaAdapter` + `ExternalSocialApi` | Keep `SocialStrategy` if not implementing Adapter |
| D5 | Command scope | 4 commands (open/close event, archive donor, assign volunteer) | More commands need more inverse service hooks |
| D6 | Facade name | `AidDistributionFacade` | Rename class and controller wiring |
| D7 | Default admin | `admin` / `admin123`, forced change on first login | Change seed logic and README |
| D8 | Empty `persistence/` | Delete it | Keep only if a repository layer returns |

The command undo hooks are part of the design, not an open question: add `EventService.restoreStatus(long, Event.Status)`, `DonationService.setDonorActive(long, boolean)`, and `VolunteerService.unassign(int)`. Without them, undo would be wrong for `DRAFT → OPEN`.

---

## See also

- [`changes.md`](./changes.md) — workstreams, acceptance criteria, and decisions
- [`difference.md`](./difference.md) — the doc ↔ code audit that motivated this design
- [`AGENTS.md`](../AGENTS.md) — diagram rules and build commands
- [`class_diagrams.md`](./class_diagrams.md) — earlier course-style diagrams (stale where they conflict with this document)
- [`diagrams/merged/class-diagram.mermaid`](../diagrams/merged/class-diagram.mermaid) — merged diagram to regenerate after the workstreams land
