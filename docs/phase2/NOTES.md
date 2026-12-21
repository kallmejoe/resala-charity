# Resala Charity System — Working Notes

My understanding of the project and what we need to build in Phase 2.

## What the system is

A desktop app for a non-profit (Resala) that manages the organization's daily
operations: donations, payments, volunteers, events, beneficiaries, and
communication. Built with **Java 17 + Maven + SQLite + JavaFX**.

Goal: a clean, layered, pattern-driven codebase that is easy to extend and demo.

## Core modules

### 1. Donations & Donors

- Donor CRUD (name, type, email, phone, active).
- Donation types: **online, check, in-kind** (Factory).
- Receipts and tax documents (Decorator).
- Yearly statement per donor.
- Donation statuses: pending, completed, cancelled, refunded, failed.

### 2. Payments

- Payment methods: **cash, card, wallet** (Strategy).
- Gateway integration through an **Adapter** over a fake provider.
- Payment records + settlement against donations.
- Full flow: create payment → process → settle donation → record result.

### 3. Volunteers

- Volunteer CRUD with skills and availability.
- Assign volunteers to events only if available and qualified.
- Track volunteer hours.
- Generate certificates after 20 verified hours.

### 4. Events

- Event types (lookup table) and event CRUD.
- Lifecycle: **DRAFT → OPEN → CLOSED** (State).
- Registration, capacity, attendance tracking.
- Notify registered attendees when an event changes (Observer).

### 5. Beneficiaries

- Beneficiary CRUD with needs.
- Distribution history (who got what, when).
- Distribution policies: equal, by need, FIFO (Strategy).

### 6. Communication

- Channels: **email, SMS, social** (Strategy).
- One `Notifier` that can switch channel at runtime.
- Donation and event observers trigger messages.

### 7. Admin & Lookups

- Staff-maintained lookup tables: event types, skills, need types.
- User roles and admin-only pages.
- Audit log of important actions.

## Phase 2 requirements → features

| Requirement             | What to build                                            |
| ----------------------- | -------------------------------------------------------- |
| Command Pattern         | Undo/redo + action log for admin actions                 |
| Adapter Pattern         | Payment gateway adapter over the fake provider           |
| Facade Pattern          | One app facade the UI calls for every operation          |
| Template Method Pattern | Shared report/receipt generation skeleton                |
| Iterator Pattern        | Custom filtered iteration over donations/volunteers      |
| State Pattern           | Event lifecycle (draft/open/closed) with allowed actions |
| Proxy Pattern           | Admin service proxy that checks the current user's role  |
| Admin Pages             | Users, roles, lookup tables, audit log                   |
| Payment Module          | Full payment + settlement flow                           |
| Core Module Management  | DB/config/lifecycle wiring in one place                  |
| All System Working      | End-to-end integration across all modules                |

## Architecture

- **MVC**, layered: `view → controller/facade → service → repository → SQLite`.
- Services never do I/O; views never contain business logic.
- Each module exposes a service interface; other modules depend on the interface.
- JavaFX is the main UI; keep it thin and call the facade only.

## Suggested build order

1. Core: config, database manager, schema, transaction handling.
2. Models + repositories (SQLite implementations).
3. Services and Phase 2 patterns (Command, Adapter, Facade, etc.).
4. Controllers / facade wiring.
5. JavaFX screens (dashboard, donations, payments, volunteers, events, beneficiaries, admin).
6. Tests + full integration pass.

## Notes from Phase 1

Phase 1 already had working versions of donations, payments, volunteers, events,
beneficiaries, notifications, lookup tables, an audit log, and both console and
JavaFX UIs. That code was deleted on this branch to rebuild cleanly, but it is
still available on `main` and in git history if we want to reuse ideas or logic.
