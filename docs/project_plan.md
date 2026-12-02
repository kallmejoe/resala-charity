# Non-Profit Charity Management System — Development & Design Plan

**Course:** CSE336 (Spring 2026)

**Team Size:** 6 Members

**Tech Stack:** Java + Pure JavaFX (no FXML) + SQLite (JDBC) + MVC

## 1. Execution Strategy (Keep It Simple)

To avoid merge conflicts and keep the codebase straightforward:

* **Strict Package Ownership:** Each member only writes code inside their assigned package (`core`, `donation`, `volunteer`, `event`, `beneficiary`, `communication`).

* **Shared Foundation First:** Module 1 (`core`) sets up `DatabaseConnection`, `User`, and `MainWindow` first so all other modules can plug in their tabs and run SQL queries immediately.

* **No Extra Patterns:** Stick strictly to the **13 patterns** from the course document. No DAO/Repository layer—just simple SQLite JDBC methods inside Models/Controllers.

* **Flagged Patterns (Pending Lecture Coverage):**
  * **Proxy (`core/`)** — Use a simple `if (currentUser.isAdmin())` check until covered.
  * **Template Method (`donation/`)** — Use a plain `processDonation()` method in `DonationController` until covered.
  * **Iterator (`volunteer/`)** — Use a standard Java `for-each` loop over `List<Volunteer>` until covered.

* **Two-Phase Delivery:** Build and verify all **Phase 1** items (Class Diagram, 6 Phase 1 patterns, Lookup CRUD) before moving to **Phase 2** (remaining 7 patterns, full UI polish, end-to-end testing).

## 2. Module Dependencies & Build Order

| Order | Package | Owner | Depends On | Provides to Other Modules |
| ----- | ----- | ----- | ----- | ----- |
| **1** | `core/` | Member 1 | None | `DatabaseManager` (Singleton), `TransactionManager`, `ConfigManager`, `AuditLogManager` |
| **2** | `payment/` | Cross-cutting | `core/` | Payment processing: `PaymentService`, `PaymentGateway`, `PaymentMethod` strategies, `FakePaymentGatewayAdapter`, idempotency, fees, settlement |
| **3** | `communication/` | Member 6 | `core/` | `Notifier` (Strategy + Adapter) for sending alerts/emails/SMS/social |
| **4** | `donation/` | Member 2 | `core/`, `payment/` | Donation records & funds data; online donations require completed payment *(Template Method: Flagged)* |
| **5** | `volunteer/` | Member 3 | `core/` | Volunteer records, task assignments (Command), hours, & certificates *(Iterator: Flagged)* |
| **6** | `event/` | Member 4 | `core/`, `communication/` | Event records, registrations, & Observer/State management |
| **7** | `beneficiary/` | Member 5 | `core/`, `donation/`, `communication/` | Beneficiary records & aid distribution *(Strategy: distribution policies)* |

## 3. Shared SQLite Database Tables (Draft)

All tables are initialized once at startup by `core/DatabaseManager.java`:

* **`users`**: `id`, `username`, `password`, `role` (`ADMIN` or `CLIENT`), `full_name`, `email`, `phone`

* **`lookup_items`**: `id`, `category` (`DONATION_TYPE`, `EVENT_TYPE`, `SKILL`, `NEED`), `name`

* **`donations`**: `id`, `donor_id`, `amount`, `method` (`ONLINE`, `CHECK`, `IN_KIND`), `type_id`, `date`, `receipt_text`

* **`volunteers`**: `id`, `user_id`, `skills`, `availability`, `total_hours`

* **`volunteer_tasks`**: `id`, `volunteer_id`, `task_name`, `hours_logged`, `status`

* **`events`**: `id`, `title`, `type_id`, `event_date`, `state` (`PLANNED`, `OPEN`, `ONGOING`, `COMPLETED`)

* **`event_registrations`**: `id`, `event_id`, `user_id`, `ticket_code`, `attended`

* **`beneficiaries`**: `id`, `user_id`, `need_id`, `status`, `impact_notes`

* **`aid_distributions`**: `id`, `beneficiary_id`, `donation_id`, `description`, `date`

* **`notifications`**: `id`, `recipient_id`, `channel` (`EMAIL`, `SMS`, `SOCIAL`), `message`, `sent_at`

* **`payment_methods`**: `id`, `name` (`CASH`, `CARD`, `WALLET`)

* **`payments`**: `id`, `payer_type`, `payer_id`, `amount_minor`, `fee_minor`, `currency` (`EGP`), `payment_method_id`, `status` (`PENDING`, `PAID`, `FAILED`), `idempotency_key`, `failure_code`, `failure_message`, `notes`, `reference_type`, `reference_id`, `created_at`, `updated_at`, `paid_at`

## 4. Class Diagram Plan (Module-by-Module)

We will design the class diagrams one module at a time, then **Member 3** will merge all 7 into one master UML Class Diagram for Phase 1 submission.

1. **Step 1 — Module 1 (`core`) Diagram**

   * `DatabaseConnection` (**Singleton**)

   * `User`, `LookupItem`, `LookupController`, `LookupView`, `LoginView`, `MainWindow` (**MVC**)

   * `AdminAction`, `RealAdminAction`, `AdminActionProxy` (**Proxy — [FLAGGED: Not Covered Yet]**)

2. **Step 2 — Module 6 (`communication`) Diagram**

   * `NotificationStrategy`, `EmailStrategy`, `SmsStrategy`, `NotificationContext` (**Strategy**)

   * `ExternalSocialApi`, `SocialMediaAdapter` (**Adapter**)

   * `CommunicationView`, `CommunicationController` (**MVC**)

3. **Step 3 — Module 7 (`payment`) Diagram**

   * `Payment`, `PaymentService`, `PaymentRequest`, `PaymentCommand`, `PaymentOutcome` (core payment flow)

   * `PaymentGateway` interface, `FakePaymentGatewayAdapter`, `FakePaymentProvider` (**Adapter**)

   * `PaymentMethod` interface, `CashPaymentMethod`, `CardPaymentMethod`, `WalletPaymentMethod` (**Strategy**)

   * `PaymentStatus` enum (PENDING → PAID/FAILED) (**State**)

   * `PaymentError` enum, `PaymentException`, `GatewayResult`, `PaymentInstrument`, `CardDetails`, `WalletDetails`

   * `PaymentSettlement` interface, `DonationPaymentSettlement` (settles payments into donations)

   * `TransactionManager` (transactional wrapper)

4. **Step 4 — Module 2 (`donation`) Diagram**

   * `Donation`, `OnlineDonation`, `CheckDonation`, `InKindDonation`, `DonationFactory` (**Factory**)

   * `Receipt`, `BasicReceipt`, `ReceiptDecorator`, `TaxInfoDecorator`, `ThankYouNoteDecorator` (**Decorator**)

   * `DonationProcessor`, `StandardDonationProcessor` (**Template Method — [FLAGGED: Not Covered Yet]**)

   * `DonationView`, `DonationController` (**MVC**)

5. **Step 5 — Module 3 (`volunteer`) Diagram**

   * `Volunteer`, `VolunteerCollection`, `VolunteerIterator` (**Iterator — [FLAGGED: Not Covered Yet]**)

   * `VolunteerCommand`, `AssignTaskCommand`, `LogHoursCommand`, `CommandInvoker` (**Command**)

   * `VolunteerView`, `VolunteerController` (**MVC**)

6. **Step 6 — Module 4 (`event`) Diagram**

   * `EventSubject`, `EventObserver`, `AttendeeObserver` (**Observer**)

   * `EventState`, `PlannedState`, `OpenState`, `OngoingState`, `CompletedState` (**State**)

   * `Event`, `EventView`, `EventController` (**MVC**)

7. **Step 7 — Module 5 (`beneficiary**) Diagram**

   * `Beneficiary`, `AidDistribution`

   * `AidDistributionFacade` (**Façade** — connects `Beneficiary`, `Donation`, and `NotificationContext`)

   * `BeneficiaryView`, `BeneficiaryController` (**MVC**)

8. **Step 8 — Master Diagram Integration (Member 3)**

   * Combine all 7 module diagrams and draw cross-module dependency arrows (`core` ← all modules; `communication` ← `event` & `beneficiary`; `donation` ← `beneficiary`; `payment` ↔ `donation`).

## 5. Phase Milestones Checklist

### Phase 1 (Before Mid-Term — 5 Marks)

* [ ] Master Class Diagram completed (all 7 modules)

* [ ] `DatabaseManager` (**Singleton**) & SQLite tables working

* [ ] Basic **MVC** shell (`MainWindow` + Login + tabs)

* [ ] Admin **CRUD Lookup Tables** working

* [ ] **Factory** & **Decorator** implemented in `donation/`

* [ ] **Observer** implemented in `event/`

* [ ] **Strategy** implemented in `communication/`

* [ ] **Payment** module implemented (`PaymentService`, `PaymentMethod` strategies, `FakePaymentGatewayAdapter`, idempotency, fees, settlement)

* [ ] Extended Client Requirements collected and added to `requirements.md`

### Phase 2 (Before Final Exam — 10 Marks + 10 Marks Oral)

* [ ] **Proxy** implemented in `core/` *(FLAGGED — pending lecture coverage)*

* [ ] **Template Method** implemented in `donation/` *(FLAGGED — pending lecture coverage)*

* [ ] **Iterator** implemented in `volunteer/` *(FLAGGED — pending lecture coverage)*

* [ ] **Command** implemented in `volunteer/`

* [ ] **State** implemented in `event/`

* [ ] **Façade** implemented in `beneficiary/`

* [ ] **Adapter** implemented in `communication/`

* [ ] All Admin pages & unified Client portal working end-to-end

* [ ] Each member prepares to explain their module & patterns for the Individual Oral Discussion

## 6. Simple Git Workflow

* `main` branch always stays runnable.

* Each member works on their own branch: `module-core`, `module-payment`, `module-donation`, `module-volunteer`, `module-event`, `module-beneficiary`, `module-communication`.

* Merge `module-core` into `main` first, then everyone pulls `main` before starting their module code.