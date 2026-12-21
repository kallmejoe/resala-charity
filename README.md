# Resala Charity System

JavaFX + SQLite app for Resala: donations and online payments, events, volunteers, beneficiaries,
messaging, and admin pages. **Phase 2 code is built from the class diagram**
(`docs/phase2/class-diagram-v2.drawio`) and a checker proves the two match.

## Requirements

- JDK 17+
- Maven 3.9+

## Run

```bash
mvn javafx:run
```

One window: log in, then you see the **user control panel** (USER) or the **admin pages** (ADMIN).

| Username | Password | Role |
|----------|----------|------|
| `admin`  | `admin`  | ADMIN |
| `user`   | `user`   | USER  |

You can also create a USER account from the login screen.
The database is created at `data/resala-phase2.db` on first run (git-ignored). Delete the file to start fresh
(do this once after pulling schema changes, e.g. the AUTOINCREMENT ids).
The schema and seed data are in `src/main/resources/schema.sql`.

> Passwords are stored as plain text for the demo (`SimplePasswordHasher`). Replace it before real use.

## Test and check

```bash
mvn test                                   # 72 tests: every pattern, the business rules, 3 end-to-end stories + GUI helpers
python3 docs/phase2/check_diagram.py       # after mvn compile: does the code match the class diagram?
```

`check_diagram.py` compares every class in the diagram with the compiled code (javap). It checks the class
kind, fields, methods (visibility, static/abstract/final, parameter count), extends/implements, and every
arrow. Expected output: `OK: the code matches the class diagram.`

Screenshots of every screen (optional, needs a display or `xvfb-run`):

```bash
mvn -q test-compile dependency:build-classpath -Dmdep.outputFile=cp.txt -Dmdep.includeScope=test
xvfb-run -a java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.gui.GuiSnapshots
# -> target/gui-snapshots/*.png
```

## Demo data and the full GUI walkthrough

To see the app full of life (six months of donations, events in every state, volunteers with
certificates, families with aid history, messages), build a demo database and point the app at it:

```bash
mvn -q test-compile dependency:build-classpath -Dmdep.outputFile=cp.txt -Dmdep.includeScope=test
mv data/resala-phase2.db data/resala-phase2.backup.db      # keep your own data, if any
java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.DemoData data/resala-phase2.db
mvn javafx:run
```

Demo members log in with their username and the password `demo1234` (for example `ahmed.hassan`,
who has a certificate); `admin`/`admin`, `user`/`user` and the staff account `sara.staff` work too.

The walkthrough does every action of the app through the real window, the way a person would, and checks
each result on screen and in the database (about 190 checks, a screenshot per step). It changes the
database, so give it its own copy:

```bash
java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.DemoData target/walk.db
xvfb-run -a java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.gui.GuiWalkthrough \
    target/walk.db target/walkthrough target/walkthrough.md
# -> target/walkthrough.md (PASS/FAIL list) and target/walkthrough/*.png
```

## Where each pattern lives

| Pattern | Package / classes |
|---|---|
| MVC | `gui`: `MainWindow` (view), `Controller` + `AppController`, `ModelObserver`; the model is `facade` + services + entities |
| Facade | `facade.ResalaFacade` |
| Singleton | `core.DatabaseManager` |
| Strategy | `notification` (Notifier + Email/Sms/Social), `payment` (PaymentMethod), `beneficiary` (DistributionPolicy) |
| Observer | `event`: EventSubject / EventService, EventObserver, AttendeeNotificationObserver, AuditObserver |
| State | `event`: Event + EventState (Planned / Open / Ongoing / Completed) |
| Factory Method | `donation`: DonationCreator + Online/Check/InKind creators |
| Decorator | `donation`: Receipt, BasicReceipt, ReceiptDecorator, Tax/ThankYou decorators |
| Adapter | `payment`: PaymentGateway, FakePaymentGatewayAdapter, FakePaymentProvider |
| Command | `command`: CommandManager, Command, RecordDonation/AssignVolunteer/RecordDistribution commands |
| Template Method | `report`: ReportGenerator + Donation/Volunteer/Impact reports |
| Proxy | `admin`: AdminService, AdminServiceProxy, RealAdminService |

Design notes, requirement traceability and the Head First mapping are in `docs/phase2/DESIGN.md`.

## Maintenance

The `final_patches` branch is a round of bug fixes, dead-code removal and safe simplifications
(kept every design pattern). The full list of changes, and what was reviewed and deliberately left
alone, is in [`patches.md`](patches.md).
