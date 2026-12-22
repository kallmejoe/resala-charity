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

## Test

```bash
mvn test
```

## Class diagram

![Class diagram](docs/phase2/class-diagram-v2.png)

Editable file: [`class-diagram-v2.drawio`](docs/phase2/class-diagram-v2.drawio) (open it with draw.io).

## Design patterns

| Pattern | Where (`com.resala...`) |
|---|---|
| MVC | `gui` (views), `controller` (`AppController` sends each action to a feature controller), services (model) |
| Facade | `donation.DonationFacade` (donations, payments and receipts) |
| Singleton | `core.DatabaseManager` |
| Strategy | `notification`, `payment.PaymentMethod`, `beneficiary.DistributionPolicy` |
| Observer | `event.EventSubject`, `event.EventObserver` |
| State | `event.EventState` |
| Factory Method | `donation.DonationCreator` |
| Decorator | `donation.ReceiptDecorator` |
| Adapter | `payment.FakePaymentGatewayAdapter` |
| Command | `command.CommandManager` (undo on the Volunteers and Beneficiaries pages) |
| Template Method | `report.ReportGenerator` |
| Proxy | `controller.ControllerProxy` (checks login and admin before each controller) |
| Builder | `donation.DonationRequest.Builder` (fills only the parts a donation type needs) |
