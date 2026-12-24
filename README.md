# Resala Charity System

A JavaFX + SQLite desktop app for the Resala charity: donations and payments, events, volunteers,
beneficiaries, messaging and admin pages.

## Run

Needs JDK 17+ and Maven 3.9+.

```bash
mvn javafx:run
```

| Username | Password | Role |
|----------|----------|-------|
| `admin`  | `admin`  | ADMIN |
| `user`   | `user`   | USER  |

The database is created at `data/resala-phase2.db` on the first run. Delete that file to start fresh.
If you have an old one, delete it: passwords are hashed now, so old accounts cannot log in.

### Demo data

To fill an empty database with about 13 months of demo data, close the app and run:

```bash
mvn test-compile exec:java@demo-data
```

It adds nothing if the database already has data. Members log in with their name and the password `demo1234`,
for example `sharqawy.wael`.

## Test

```bash
mvn test
```

## Data access

`core.Db` has no `Optional`-returning helpers:

- `Db.first(...)` returns the first row, or `null` when there is none.
- `Db.oneOrThrow(..., notFoundMessage, ...)` returns the first row, or throws
  `IllegalArgumentException(notFoundMessage)` when there is none.

Service lookups that may miss (e.g. `AuthService.findByUsername`,
`VolunteerService.volunteerForUser`) return the object or `null`; the getters
that must find a row (`getEvent`, `getDonation`, ...) throw instead.

## Class diagram

![Class diagram](docs/phase2/class-diagram-v2.png)

Editable file: [`class-diagram-v2.drawio`](docs/phase2/class-diagram-v2.drawio) (open it with draw.io).

## Design patterns

| Pattern | Where (`com.resala...`) |
|---|---|
| MVC | `gui` (views), `controller` (`AppController` creates 7 controllers, with one method per action), services (model) |
| Facade | `donation.DonationFacade` (donations, payments and receipts) |
| Singleton | `core.DatabaseManager` |
| Strategy | `notification`, `payment.PaymentMethod`, `beneficiary.SharePolicy` |
| Observer | `event.EventSubject`, `event.EventObserver` |
| State | `event.EventState` |
| Factory Method | `donation.DonationCreator` |
| Decorator | `donation.ReceiptDecorator` |
| Adapter | `payment.FakePaymentGatewayAdapter` |
| Command | `command.CommandManager` (undo on the Volunteers and Beneficiaries pages) |
| Template Method | `report.ReportGenerator` |
| Proxy (protection) | `controller.DonationControllerProxy` and the other 6 `...ControllerProxy` classes (check login, admin and "only your own") |
| Proxy (virtual) | `report.ReportProxy` (loads a report only when it is opened) |

## Report

The design patterns report is `docs/report/main.pdf`. To rebuild it after editing the `.tex` files:
`cd docs/report && latexmk -pdf main.tex`. Its pictures come from `docs/report/figures/class-diagram.pdf`,
which is the class diagram exported from draw.io as a PDF.
