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

The design patterns report is `docs/report/main.pdf`.
