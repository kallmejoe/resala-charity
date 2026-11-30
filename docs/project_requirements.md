# Non-Profit Charity Management System — Requirements Specification

**Course:** CSE336

**Term:** Spring 2026

**Assessment:** Major Assessment Task (Parts 1 & 2)

**Team Size:** 6 Members

## 1. Project Overview & Technical Constraints

The goal of this project is to build a simple, clean, and maintainable charity management system for a non-profit organization. The system streamlines donations, volunteer tracking, event organization, beneficiary aid, and multi-channel communication using **only** the design patterns specified in the course assessment document.

### Technical Stack & Simplicity Rules

* **Language:** Java

* **UI Framework:** JavaFX (Pure Java code only — no FXML/SceneBuilder)

* **Database:** SQLite via standard JDBC (simple SQL queries inside Models/Controllers — no DAO/Repository pattern)

* **Architecture:** MVC (Model-View-Controller)

* **User Interface:** A single unified JavaFX application (`MainWindow`) that adapts after login:

  * **Client UI:** One unified portal where clients can donate, volunteer, register for events, view beneficiary aid/status, and check notifications.

  * **Admin UI:** Management tabs for lookup tables, donations, volunteers, events, beneficiaries, and communications.

* **Design Pattern Rule:** Strictly limited to the **13 patterns** listed in the course document. No additional patterns will be introduced unless explicitly approved.

* **Flagged Patterns (Not Covered Yet in Lectures):**
  * **Proxy** (`core/`) — *Pending.* Interim workaround: simple `if (currentUser.isAdmin())` check in controllers.
  * **Template Method** (`donation/`) — *Pending.* Interim workaround: plain `processDonation()` method in `DonationController`.
  * **Iterator** (`volunteer/`) — *Pending.* Interim workaround: standard Java `for-each` loop over `List<Volunteer>` in `VolunteerController`.

### Key Non-Functional Objectives

* **Flexibility:** Adaptable to changing requirements without major rewrites.

* **Maintainability:** Simple, well-structured, and easy-to-read codebase.

* **Reusability:** Use of course design patterns to reduce code duplication.

## 2. Functional Requirements & 6-Member Module Division

Each team member owns one self-contained package under `src/` to enable parallel development and avoid merge conflicts.

```
src/
├── Main.java
├── GuiMain.java
├── core/            (Member 1)        — DatabaseManager (Singleton), TransactionManager, ConfigManager, AuditLogManager
├── payment/         (Cross-cutting)   — PaymentService, PaymentMethod strategies, FakePaymentGatewayAdapter, idempotency, fees, settlement
├── donation/        (Member 2)
├── volunteer/       (Member 3)
├── event/           (Member 4)
├── beneficiary/     (Member 5)
└── communication/   (Member 6)
```

### Module 1: Core, Auth & Lookup Tables (Member 1)

* Manage SQLite database connection and table initialization.

* Provide login and role-based access (Admin vs. Client) inside a unified `MainWindow`.

* Provide Admin CRUD screens for lookup tables (Donation Types, Event Types, Skills, Beneficiary Needs).

* **Phase 1 Patterns:** Singleton (`DatabaseConnection`), MVC (app shell)

* **Phase 2 Pattern:** Proxy (`AdminActionProxy` for role-based access control) — **[FLAGGED: Not Covered Yet]**

### Module 2: Donation Management (Member 2)

* Track donor profiles, donation amounts, and donation methods (Online, Check, In-Kind).

* Generate donation receipts and tax-related text documents.

* Provide Client donation form/history and Admin donation management table.

* **Phase 1 Patterns:** Factory (`DonationFactory`), Decorator (`ReceiptDecorator` for tax info/notes)

* **Phase 2 Pattern:** Template Method (`DonationProcessor` defining fixed processing steps) — **[FLAGGED: Not Covered Yet]**

### Module 3: Volunteer Management (Member 3)

* Maintain volunteer profiles, skills, and availability.

* Assign volunteers to tasks/events based on preferences and qualifications.

* Track logged volunteer hours and generate simple volunteer certificates.

* Lead the integration of all 6 module class diagrams into the final UML diagram.

* **Phase 1 Focus:** MVC setup + Class Diagram integration

* **Phase 2 Patterns:** Command (`AssignTaskCommand`, `LogHoursCommand` with undo), Iterator (`VolunteerIterator` to browse/filter) — **[Iterator FLAGGED: Not Covered Yet]**

### Module 4: Event Management (Member 4)

* Create, edit, and track events (fundraisers, workshops, outreach programs).

* Handle event registration, simple ticket IDs, and attendance tracking.

* Send event reminders and updates to registered attendees.

* **Phase 1 Pattern:** Observer (`EventSubject` notifying registered attendees on updates)

* **Phase 2 Pattern:** State (`EventState`: Planned → Open → Ongoing → Completed)

### Module 5: Beneficiary Management (Member 5)

* Store beneficiary profiles and their specific needs.

* Track the distribution of resources and services to beneficiaries.

* Record basic program impact evaluations/notes.

* Assist with SQLite test data and CRUD verification in Phase 1.

* **Phase 1 Focus:** MVC setup + SQLite test data

* **Phase 2 Pattern:** Façade (`AidDistributionFacade` coordinating aid checks, distribution, and notifications)

### Module 6: Communication Module (Member 6)

* Facilitate communication between the organization, donors, volunteers, and beneficiaries.

* Support simulated Email and SMS notifications (logged to SQLite and visible in Client inbox).

* Integrate with a simulated external social media API for outreach posts.

* **Phase 1 Pattern:** Strategy (`NotificationStrategy`: `EmailStrategy`, `SmsStrategy`)

* **Phase 2 Pattern:** Adapter (`SocialMediaAdapter` wrapping a mock `ExternalSocialApi`)

### Module 7: Payment Module (Cross-cutting)

* Process donations and other payments through multiple methods (Cash, Card, Wallet).

* Support idempotent payments via idempotency keys (safe retries).

* Apply per-method processing fees (Cash: 0%, Card: 2.75%, Wallet: 1.5%).

* Integrate with a fake payment gateway for simulated transactions (no real money moved).

* Settle successful online payments into donation records via `DonationPaymentSettlement`.

* Provide payment history, lookup by idempotency key, and retry logic for transient failures.

* **Phase 1 Pattern:** Strategy (`PaymentMethod`: `CashPaymentMethod`, `CardPaymentMethod`, `WalletPaymentMethod`)

* **Phase 1 Pattern:** Adapter (`FakePaymentGatewayAdapter` wrapping `FakePaymentProvider`)

* **Phase 1 Pattern:** Command (`PaymentCommand` encapsulating a payment request)

* **Phase 1 Pattern:** State (`PaymentStatus`: PENDING → PAID / FAILED with state-specific validation)

### Extended Client Requirements

* *Status: To be collected and added later.*

## 3. Project Deliverables

1. **Class Diagrams:** Detailed UML class diagrams showing classes, attributes, methods, and relationships for all 7 modules.

2. **Implementation Code:** Complete, working, commented Java/JavaFX/SQLite code adhering to MVC and all 13 design patterns.

3. **Client Requirements Document:** Extended user requirements added on top of the baseline above.

4. **Individual Oral Discussion:** Individual walkthrough and defense of the implemented patterns and working system.

## 4. Milestones & Evaluation Criteria

### Part 1 — Phase 1: Design & Core Foundations

**Deadline:** Last Lecture before Mid-Term Exam | **Total Weight:** 5 Marks

| Evaluation Item | Marks |
| ----- | ----- |
| Class Diagram | 1.0 |
| Strategy Pattern | 0.5 |
| Observer Pattern | 0.5 |
| Decorator Pattern | 0.5 |
| Factory Pattern | 0.5 |
| Singleton Pattern | 0.5 |
| MVC Architecture | 0.5 |
| Payment Module | 0.5 |
| Client Requirements | 0.5 |
| CRUD Lookup Tables | 0.5 |
| **Phase 1 Total** | **5.5** |

### Part 1 — Phase 2: Full Code Implementation

**Deadline:** Last Lecture before Final Exam | **Total Weight:** 10 Marks

| Evaluation Item | Marks | Status |
| ----- | ----- | ----- |
| Command Pattern | 1.0 | Active |
| Adapter Pattern | 1.0 | Active |
| Façade Pattern | 1.0 | Active |
| Template Method Pattern | 1.0 | **FLAGGED (Not Covered Yet)** |
| Iterator Pattern | 1.0 | **FLAGGED (Not Covered Yet)** |
| State Pattern | 1.0 | Active |
| Proxy Pattern | 1.0 | **FLAGGED (Not Covered Yet)** |
| Admin Pages | 1.0 | Active |
| Core Module Management | 1.0 | Active |
| Payment Module | 1.0 | Active |
| All System Working (End-to-End) | 1.0 | Active |
| **Phase 2 Total** | **11.0** | |

### Part 2 — Individual Oral Discussion

**Format:** Individual Student Assessment | **Total Weight:** 10 Marks

| Evaluation Item | Marks | Status |
| ----- | ----- | ----- |
| Command Pattern | 1.0 | Active |
| Adapter Pattern | 1.0 | Active |
| Façade Pattern | 1.0 | Active |
| Template Method Pattern | 1.0 | **FLAGGED (Not Covered Yet)** |
| Iterator Pattern | 1.0 | **FLAGGED (Not Covered Yet)** |
| State Pattern | 1.0 | Active |
| Proxy Pattern | 1.0 | **FLAGGED (Not Covered Yet)** |
| Admin Pages | 1.0 | Active |
| Core Module Management | 1.0 | Active |
| Payment Module | 1.0 | Active |
| All System Working | 1.0 | Active |
| **Part 2 Total** | **11.0** | |