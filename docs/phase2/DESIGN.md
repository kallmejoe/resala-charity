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
| Events | Create and manage events (with a type); open and close them; register attendees and track attendance (free) | Admin manages; users register |
| Communication | Send messages by email, SMS or social media: event updates and reminders, and donation thank-yous | The system, automatically |
| Volunteers | Volunteer profile, skills and availability; assign them to events if available and qualified; log hours; certificate at 20 hours | Admin assigns; volunteers see hours |
| Beneficiaries | Beneficiary profile and needs; record what was given to whom; choose how to split items (equal, by need, first come); track the impact of programs | Admin |
| Admin | Manage users, lookup tables (event types, skills, need types) and the audit log; undo recent actions | Admin only |
| Reports | Donation report and volunteer report | Admin |

### Decisions

| # | Question | Decision | Why |
|---|---|---|---|
| 1 | Who logs in? Which roles? | 2 roles: **ADMIN** and **USER**. A USER can be a staff member, donor or volunteer. | Simpler, and it matches link2004tw's auth code on `new_gui`. The Proxy only needs "is this an admin?". |
| 2 | Free event registration or paid tickets? | **Free** registration | Keeps payments focused on donations; fewer classes. |
| 3 | Does communication also send donation thank-yous? | **Yes**, both event notifications and donation thank-yous, through the same `Notifier` | Shows that one communication module is reused by two parts of the system. |
| 4 | Which actions can be undone? | **Proposed:** record donation (only while unpaid), assign a volunteer to an event, record a distribution. **Not undoable:** payments and messages already sent. Final choice in the Command session. | Undo only makes sense for data entry we can safely reverse. Money already charged and an SMS already sent can't be "un-done". |
| 5 | Track the impact of programs on beneficiaries? | **Yes** | It's in the original brief. |
| 6 | Client requirements we collected | None were collected, so we made up the ones below. | — |

### Client requirements (made up, realistic for Resala)

| ID | Requirement | Where it lands |
|---|---|---|
| CR1 | A donor can get a **yearly statement** of all their donations (for taxes) | Donations: Iterator over a donor's history + report |
| CR2 | A volunteer gets a **certificate after 20 verified hours** | Volunteers |
| CR3 | Donations can be linked to a **campaign/event** (e.g. a Ramadan food-box drive), so we see how much each one raised | Donations ↔ Events |
| CR4 | A beneficiary **can't receive the same kind of aid twice in the same month**, to keep distribution fair | Beneficiaries: a distribution rule |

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
- **Arrows:** the facade calls every service. Each service points only into its own zone. Only 4 arrows cross between zones: Payment→Donation, Donation→Notifier, Observer→Notifier, Assignment→Event.
- **Simplifications on purpose:** enums and lookup tables are shown by attribute type only. The Command receivers and the Singleton users are fields, not lines.
- **Payments was cut to 10 classes.** Dropped: `PaymentCommand`, `GatewayResult`, `PaymentOutcome`, `PaymentError`, `PaymentSettlement`, `DonationPaymentSettlement`.
- **Fixed from the old diagram:**
  - Factory Method was mislabelled "Abstract Factory".
  - The Command arrows now go command → receiver.
  - The Skill/Volunteer diamond was on the wrong side.
  - Added the missing `Donor`, `EventRegistration` and Event fields.
  - Removed the junk boxes and dangling arrows.
