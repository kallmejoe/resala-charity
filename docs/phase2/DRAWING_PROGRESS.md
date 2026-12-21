# Drawing Progress Tracker

## Current status

- **Current page:** 1 — Integrated System
- **Current step:** 18 — Finish the Integrated System connections
- **Status:** Waiting for the user to draw them
- **Next step after confirmation:** Review the Integrated System page, then move to the Domain Model page

## Current instruction

Add the missing connections:

```text
DonationService → DatabaseManager      persistence
PaymentService → DatabaseManager       persistence
EventService → DatabaseManager         persistence
AuthService → DatabaseManager          loads/saves accounts
DonationService ..> Receipt            builds decorated receipt
```

Use **solid arrows** for persistence and a **dashed arrow** for the receipt dependency.
Point `DonationService ..> Receipt` at the **Receipt interface**, not at `BasicReceipt`
or a concrete decorator.

## Completed steps

- [x] Step 1 — Drew `ResalaFacade` on the Integrated System page.
- [x] Step 2 — Drew `JavaFXView` above it.
- [x] Step 3 — Drew `AppController`, noted `per-screen UI controllers`, and connected both arrows.
- [x] Step 4 — Drew `NavigationController`, `Role`, and their arrows. Simplified to one `AppShell` later.
- [x] Step 5 — Drew `AuthService` and `SessionManager` with arrows from `ResalaFacade` and `AuthService`.
- [x] Step 6 — Drew `Session`, `User`, and `Role` with arrows from `SessionManager`, `Session`, and `User`.
- [x] Step 7 — Drew `DatabaseManager` as a singleton at the bottom-center.
- [x] Step 8 — Drew `DonationService`, `PaymentService`, `PaymentGateway`, `FakeGatewayAdapter`, and `FakePaymentProvider`, including the Adapter implementation arrow.
- [x] Step 9 — Drew the Factory Method creator/product hierarchy for donations.
- [x] Step 10 — Drew the Decorator receipt chain with all canonical relationships.
- [x] Step 11 — Drew the Observer + Strategy communication chain, including `EventSubject`, `EventService`, `EventObserver`, concrete observers, `Notifier`, and concrete strategies.
- [x] Step 12 — Drew the State structure for events without optional transition arrows.
- [x] Step 13 — Drew the Iterator structure for donation history; creation arrows kept as normal arrows per the book-style drawing.
- [x] Step 14 — Drew the Command structure with two concrete commands; more commands can share the same structure without changing the diagram.
- [x] Step 15 — Drew the Template Method report hierarchy.
- [x] Step 16 — Drew the Proxy structure for admin operations.
- [x] Step 17 — Re-added the Factory Method hierarchy to the current hand-drawn diagram.

## Page checklist

- [ ] Integrated System
- [ ] Domain Model
- [ ] Authentication and Role Routing
- [ ] Core + Singleton
- [ ] Factory Method
- [ ] Decorator
- [ ] Observer
- [ ] Strategy
- [ ] Command
- [ ] Adapter
- [ ] Template Method
- [ ] State
- [ ] Proxy
- [ ] Online Donation Workflow
- [ ] Event Notification Workflow
- [ ] Admin Operation Workflow

## Notes and corrections

- 2026-11-30: Guide created. No classes have been drawn yet.
- 2026-11-30: Paused at Step 1 to discuss the purpose and boundaries of `ResalaFacade` before committing to it.
- 2026-11-30: Decision confirmed — keep one thin `ResalaFacade` for high-level use-case coordination; business rules remain in services. Step 1 completed.
- 2026-11-30: Paused at Step 3 to discuss the MVC controller role and avoid creating one god `AppController`.
- 2026-11-30: Step 3 completed — `AppController` represents separate per-screen controllers. User requested shorter responses and bigger drawing steps.
- 2026-11-30: Step 4 completed. Clarified that controller-to-facade and controller-to-navigation arrows happen at different times: facade during operations, navigation once after login.
- 2026-11-30: Simplified UI routing — removed the need for multiple home classes and `NavigationController`; one `AppShell` shows the menu allowed by `user.role`. Added `USER_QUESTIONS.md`.
- 2026-12-18: Iterator removed from the design (no longer required); Step 13 above is history only.
