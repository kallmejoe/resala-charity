# Resala Charity — Design (Phase 2)

> Our own design decisions, written in our own words.
> This is also the team's study sheet: anyone should be able to explain every pattern from it.
> Order: understand → decide → write here → draw → code.

## 1. What the system does

_Agreed in Stage 1. Plain words only, no patterns yet._

| Module | What it does | Who uses it |
|---|---|---|
| Accounts | Log in, register, keep track of who is logged in, show a menu based on the role | Everyone |
| Donations | Manage donors; record online, check or in-kind donations; give receipts (with tax and thank-you parts); show a donor's history and yearly statement | Admin records; a user sees their own |
| Payments | Pay an online donation by cash, card or wallet through a (fake) payment gateway; keep the payment record and its status | User pays, admin views |
| Events | Create, edit and delete events (with a type); lifecycle Planned → Open → Ongoing → Completed; free registration with a ticket code; track attendance; send reminders | Admin manages; users register |
| Communication | Send messages by email, SMS or social media to donors, volunteers and beneficiaries (event updates, reminders, thank-yous, direct messages); every message is saved to the user's inbox | System + admin |
| Volunteers | Volunteer profile, skills and availability; assign them to events and tasks based on qualifications and preferences; log hours; certificate at 20 hours | Admin assigns; volunteers see hours |
| Beneficiaries | Beneficiary profile and needs; record what was given to whom; choose how to split items (equal, by need, first come); record impact notes and report on program impact | Admin |
| Admin | Manage users, lookup tables (event types, skills, need types) and the audit log; undo recent actions | Admin only |
| Reports | Donation, volunteer and impact reports | Admin |
| User control panel | A logged-in user sees their donations, event registrations and tickets, volunteer hours, and inbox | Every USER |

### Decisions

| # | Question | Decision | Why |
|---|---|---|---|
| 1 | Who logs in? Which roles? | 2 roles: **ADMIN** and **USER**. A USER can be a staff member, donor or volunteer. | Simpler, and it matches link2004tw's auth code on `new_gui`. The Proxy only needs "is this an admin?". |
| 2 | Free event registration or paid tickets? | **Free** registration; each registration gets a ticket code (the brief asks for ticketing) | Keeps payments focused on donations; fewer classes. |
| 3 | Does communication also send donation thank-yous? | **Yes**, both event notifications and donation thank-yous, through the same `Notifier` | Shows that one communication module is reused by two parts of the system. |
| 4 | Which actions can be undone? | **Proposed:** record donation (only while unpaid), assign a volunteer to an event, record a distribution. **Not undoable:** payments and messages already sent. Final choice in the Command session. | Undo only makes sense for data entry we can safely reverse. Money already charged and an SMS already sent can't be "un-done". |
| 5 | Track the impact of programs on beneficiaries? | **Yes** | It's in the original brief. |
| 6 | Client requirements | Keep the **CR1–CR7 already submitted in Phase 1** (`docs/requirements/client-requirements.md`) | They were already graded; the design covers all of them (see §5). |
| 7 | Official rubric | `PROJECT.md` (the original brief) | Confirmed by the user. Team-spec extras (idempotency/retry, DonationType lookup) are left out to keep it simple. |
| 8 | Event lifecycle | 4 states: Planned → Open → Ongoing → Completed | Matches the team spec for Events. |

### Client requirements (from Phase 1)

| ID | Requirement (short) | Covered by |
|---|---|---|
| CR1 | Year-end statement per donor | `DonationService.yearlyStatement`, `DonorDonationIterator` |
| CR2 | Assignments checked against availability and skill | `Volunteer.isQualifiedFor`, `VolunteerService.assign` |
| CR3 | Certificate only after 20 verified hours | `Certificate`, `VolunteerService.getCertificate` |
| CR4 | Attendees told automatically when an event changes | `EventSubject.notifyObservers`, `AttendeeNotificationObserver` |
| CR5 | One aid history per beneficiary, checked before giving again | `BeneficiaryService.history`, `BeneficiaryService.canReceive` |
| CR6 | Staff maintain event types, skills and needs themselves | `AdminService.updateLookup`, `AdminView` |
| CR7 | One message screen, channel switchable immediately | `Notifier.setStrategy`, `ResalaFacade.sendMessage` |

## 2. Patterns

Each pattern has the same five parts. **Problem** is the problem in Resala that made us need it. **Pattern** is the one we chose and why it fits. **Classes** lists the classes, labelled with their roles in the pattern. **Without it** is what would break or get ugly without it. **Dr questions** are the questions she might ask, with our answers.

### Phase 1
#### Strategy
#### Observer
#### Factory Method
#### Decorator
#### Singleton
#### MVC
#### Facade

### Phase 2
#### Adapter
#### State
#### Iterator
#### Template Method
#### Command
#### Proxy

## 3. Non-pattern requirements
#### Payment module
#### Admin pages
#### Core module management

## 4. Class diagram

- Source: [`class-diagram-v2.drawio`](class-diagram-v2.drawio), with a rendered copy in [`class-diagram-v2.png`](class-diagram-v2.png). The old `Resala Charity - main.drawio` on Drive is left untouched.
- **Layout:** MVC + Facade at the top. Below that, Command, Reports, Accounts and Admin. Then the modules: Payments, Donations, Communication, Events, Volunteers and Beneficiaries. The Singleton is at the bottom.
- **Arrows:** the facade calls every service (and the Notifier). Each service points only into its own zone. Only 4 arrows cross between zones: Payment→Donation, Donation→Notifier, Observer→Notifier, Assignment→Event.
- **Simplifications on purpose:** enums and lookup tables are shown by attribute type only. The Command receivers and the Singleton users are fields, not lines.
- **Payments was cut to 10 classes.** Dropped: `PaymentCommand`, `GatewayResult`, `PaymentOutcome`, `PaymentError`, `PaymentSettlement`, `DonationPaymentSettlement`.
- **Fixed from the old diagram:**
  - Factory Method was mislabelled "Abstract Factory".
  - The Command arrows now go command → receiver.
  - The Skill/Volunteer diamond was on the wrong side.
  - Added the missing `Donor`, `EventRegistration` and Event fields.
  - Removed the junk boxes and dangling arrows.

## 5. Requirements traceability

Every requirement from the brief (`PROJECT.md`) and every graded item, mapped to where the class diagram covers it.
Check: every name in backticks below exists in `class-diagram-v2.drawio`.

### Brief — system components

| Requirement | Covered by |
|---|---|
| Track donor info, donation amounts and types | `Donor`, `Donation`, `OnlineDonation`, `CheckDonation`, `InKindDonation` |
| Donation receipts and tax documents | `Receipt`, `TaxReceiptDecorator`, `DonationService.getReceipt`, `DonationService.yearlyStatement` |
| Flexible donation methods (online, check, in-kind) | `DonationCreator`, `OnlineDonationCreator`, `CheckDonationCreator`, `InKindDonationCreator` |
| Volunteer info, skills, availability | `Volunteer`, `Skill` |
| Assign volunteers to tasks/events by preferences and qualifications | `VolunteerService.assign`, `VolunteerAssignment`, `Volunteer.isQualifiedFor`, `Volunteer.preferredTypes` |
| Track hours, generate certificates | `VolunteerService.logHours`, `VolunteerService.getCertificate`, `Certificate` |
| Create, manage and track events (fundraisers, workshops, outreach) | `EventService.createEvent`, `EventService.updateEvent`, `EventService.deleteEvent`, `EventType` |
| Registration, ticketing, attendance | `EventService.register`, `EventRegistration.ticketCode`, `EventService.markAttended` |
| Event reminders and communications to attendees | `EventService.sendReminder`, `AttendeeNotificationObserver` |
| Beneficiary info and needs | `Beneficiary`, `NeedType` |
| Track distribution of resources and services | `Distribution`, `BeneficiaryService.recordDistribution`, `BeneficiaryService.history` |
| Monitor and evaluate program impact | `ImpactNote`, `BeneficiaryService.addImpactNote`, `ImpactReport` |
| Communication between the organization, donors, volunteers and beneficiaries | `ResalaFacade.sendMessage`, `Notifier`, `Message`, `ResalaFacade.getInbox` |
| Email and SMS notifications | `EmailStrategy`, `SmsStrategy` |
| Social media outreach | `SocialStrategy` |

### Phase 1 grading items

| Item | Covered by |
|---|---|
| Class diagram | `class-diagram-v2.drawio` |
| Strategy | `Notifier`, `NotificationStrategy` (also `PaymentMethod`, `DistributionPolicy`) |
| Observer | `EventSubject`, `EventService`, `EventObserver` |
| Decorator | `Receipt`, `ReceiptDecorator`, `TaxReceiptDecorator`, `ThankYouReceiptDecorator` |
| Factory | `DonationCreator` |
| Singleton | `DatabaseManager` |
| MVC | `MainWindow`, `ClientPortalView`, `AdminView`, `AppController`, `Controller` (Strategy), `ModelObserver` (Observer), `ResalaFacade` + entities as the model |
| User control panel | `ClientPortalView`, `ResalaFacade.myDonations`, `ResalaFacade.myRegistrations`, `ResalaFacade.myHours`, `ResalaFacade.getInbox` |
| Client requirements | §1, CR1–CR7 |
| CRUD lookup tables | `AdminService.listLookups`, `AdminService.addLookup`, `AdminService.updateLookup`, `AdminService.deleteLookup`, `EventType`, `Skill`, `NeedType` |

### Phase 2 grading items

| Item | Covered by |
|---|---|
| Command | `CommandManager`, `Command`, `RecordDonationCommand`, `AssignVolunteerCommand`, `RecordDistributionCommand` |
| Adapter | `PaymentGateway`, `FakePaymentGatewayAdapter`, `FakePaymentProvider` |
| Facade | `ResalaFacade` |
| Template Method | `ReportGenerator`, `DonationReport`, `VolunteerReport`, `ImpactReport` |
| Iterator | `DonationCollection`, `DonationHistory`, `DonationIterator`, `AllDonationsIterator`, `DonorDonationIterator` |
| State | `EventState`, `PlannedState`, `OpenState`, `OngoingState`, `CompletedState` |
| Proxy | `AdminService`, `AdminServiceProxy`, `RealAdminService` |
| Admin pages | `AdminView`, `AdminService.manageUser`, `AdminService.viewAuditLog`, `AuditLog` |
| Payment module | `PaymentService.pay`, `PaymentService.history`, `Payment`, `PaymentMethod`, `CashPaymentMethod`, `CardPaymentMethod`, `WalletPaymentMethod`, `DonationService.markPaid` |
| Core module management | Full CRUD on every core module: `DonationService.updateDonor`, `VolunteerService.updateVolunteer`, `EventService.updateEvent`, `BeneficiaryService.updateBeneficiary`; shared core: `DatabaseManager`, `AuthService`, `SessionManager` |
| All system working | Code, not a diagram item |

## 6. Head First mapping

The grader follows *Head First Design Patterns*, so every pattern uses the same structure as the book's example.

| Pattern | In Resala | Head First example (chapter) | Same structure |
|---|---|---|---|
| Strategy | `Notifier` + `NotificationStrategy` (also `PaymentMethod`, `DistributionPolicy`) | Duck + FlyBehavior (ch.1) | context holds the strategy, `setStrategy()` swaps it at runtime |
| Observer | `EventSubject` / `EventService` + `EventObserver` | WeatherData + displays (ch.2) | `registerObserver` / `removeObserver` / `notifyObservers`; each observer keeps its subject |
| Decorator | `Receipt`, `BasicReceipt`, `ReceiptDecorator`, `TaxReceiptDecorator` | Beverage + CondimentDecorator (ch.3) | abstract component; decorator is-a and has-a component |
| Factory Method | `DonationCreator.record()` calls `createDonation()` | PizzaStore.orderPizza() calls createPizza() (ch.4) | each concrete creator creates its concrete product |
| Singleton | `DatabaseManager` | ChocolateBoiler (ch.5) | private constructor, static `uniqueInstance`, static `getInstance()` |
| Command | `CommandManager`, `Command`, `RecordDonationCommand` → `DonationService` | RemoteControl, LightOnCommand → Light (ch.6) | invoker, command with `execute()`/`undo()`, receiver |
| Adapter | `FakePaymentGatewayAdapter` | TurkeyAdapter (ch.7) | adapter implements the target and wraps the adaptee |
| Facade | `ResalaFacade` | HomeTheaterFacade (ch.7) | one simple class in front of many subsystem classes |
| Template Method | `ReportGenerator.generate()` | CaffeineBeverage.prepareRecipe() (ch.8) | final template method, abstract steps, a hook (`includeTotals()`) |
| Iterator | `DonationHistory`, `DonationIterator`, client `DonationService` | DinerMenu, DinerMenuIterator, Waitress (ch.9) | aggregate creates its iterator; iterator has `position` |
| State | `Event` + `EventState` + 4 states | GumballMachine (ch.10) | context holds one object per state + current state; states keep the context |
| Proxy | `AdminServiceProxy` | protection proxy (ch.11) | proxy and real subject implement the same interface |
| MVC | `MainWindow`, `AppController`, `ResalaFacade` | DJ View (ch.12) | view ↔ controller via an interface (Strategy); model notifies view (Observer) |

## 7. Code ↔ diagram

The Phase 2 code (branch `feature/phase2-code`, built on `new_gui`) was written **from** the class diagram,
and the diagram was not changed to fit the code.

- `docs/phase2/check_diagram.py` checks every diagram class against the compiled code. It reports any missing
  class, wrong kind, missing field or method, wrong visibility or static/abstract/final, wrong parameter count,
  missing extends/implements, or a missing arrow. Result: **89/89 classes and 104/104 relationships match**.
- Extra code the diagram does not draw (allowed by the legend): helper DTOs (`DonationRequest`, `EventRequest`),
  exceptions, the `Db`/`Money` helpers, GUI widgets (`gui/components`, `Ui`, `Shell`), the `Main`/`Launcher`
  entry points, and extra read-only service methods that the screens use.
- `MainWindow` is the view, `AppController` the controller, and `ResalaFacade` the model's front door.
  The facade calls `notifyObservers()` after every change, so the window refreshes, as in Head First's DJ View.
- Undoable actions (Command): record a donation (while it is unpaid), assign a volunteer, and give aid to a
  beneficiary. Payments and messages that were already sent are not undoable.
- Tests: one test per pattern, plus three end-to-end stories (`StoryTest`) that follow the reading guide.
