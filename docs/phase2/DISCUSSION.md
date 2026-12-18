# Resala Charity — discussion cheat-sheet

Read this the night before the discussion. For each pattern it covers:

- the problem it solves in Resala
- the classes, next to the Head First example
- one real call followed step by step
- what the code would look like without it
- how to show it in the app in under 30 seconds
- the questions the Dr is likely to ask, with short answers

Links point to the code on this branch. `S` = `src/main/java/com/resala/`.

---

## 0. Grading map (where every mark is)

> ⚠️ **Iterator (1 mark).** `PROJECT.md` still lists "Iterator Pattern | 1" in Phase 2. We removed
> Iterator (DESIGN.md decision 9). Before the discussion, confirm with the Dr that it is really not needed.

### Phase 1

| Item | Where | Show it |
|---|---|---|
| Class diagram (2) | `docs/phase2/class-diagram-v2.drawio`; `check_diagram.py` proves the code matches it | Open the diagram, then run `python3 docs/phase2/check_diagram.py` |
| Strategy (1) | `Notifier` + `NotificationStrategy` (also `PaymentMethod`, `DistributionPolicy`) | Users & messages → channel dropdown |
| Observer (1) | `EventService` (subject) + `AttendeeNotificationObserver`, `AuditObserver` | Events → Open an event → the user's inbox gets a message |
| Decorator (1) | `Receipt` + `TaxReceiptDecorator`, `ThankYouReceiptDecorator` | Donations → pick a PAID donation → Receipt → tick both boxes |
| Factory (0.5) | `DonationCreator` + 3 creators | Record donation → choose Online / Check / In-kind |
| Singleton (0.5) | `DatabaseManager` | Show the code: private constructor, `getInstance()` |
| MVC (2) | `MainWindow` (view), `AppController` (controller), `ResalaFacade` (model) | Any button: the view calls the controller, the model tells the view to refresh |
| User control panel (1) | `ClientPortalView` | Log in as `user` / `user` |
| Client requirements (0.5) | CR1–CR7, DESIGN.md table | Yearly statement, certificate at 20 hours, ... |
| CRUD lookup tables (0.5) | `AdminService` lookups, through the proxy | Lookup tables page: add, rename, delete |

### Phase 2

| Item | Where | Show it |
|---|---|---|
| Command (1) | `CommandManager`, `RecordDonationCommand`, `AssignVolunteerCommand`, `RecordDistributionCommand` | Record a donation → Undo icon in the header |
| Adapter (1) | `FakePaymentGatewayAdapter` → `FakePaymentProvider` | Pay an online donation |
| Facade (1) | `ResalaFacade` | Every screen goes through it |
| Template Method (1) | `ReportGenerator.generate()` + 3 reports | Dashboard → the 3 report tiles |
| Iterator (1) | **removed**, see the warning above | — |
| State (1) | `Event` + `PlannedState` / `OpenState` / `OngoingState` / `CompletedState` | Events → Open → Start → Complete; a wrong step shows an error |
| Proxy (1) | `AdminServiceProxy` → `RealAdminService` | Users page as admin; `AdminProxyTest` for a USER being refused |
| Admin pages (1) | `AdminView` | Every page in the admin sidebar |
| Payment module (2) | `PaymentService`, `PaymentMethod` (cash / card / wallet), `Payment` | User → donate online → pay by card → Payments page |
| Core module management (2) | Full CRUD on donors, events, volunteers and beneficiaries | Each admin page: add / edit / delete |
| All system working (3) | 53 tests + the app | `mvn test`, then the demo script (§4) |

---

## 1. The patterns

### Strategy — the channel, the payment method, the split policy

- **Problem:** the same message has to go out by email, SMS or social media, and the admin can switch at any time (CR7).
- **Classes:**
  - Context: [`Notifier`](../../src/main/java/com/resala/notification/Notifier.java#L13), which keeps the strategy and has `setStrategy()` at [L23](../../src/main/java/com/resala/notification/Notifier.java#L23).
  - Strategy: [`NotificationStrategy`](../../src/main/java/com/resala/notification/NotificationStrategy.java#L4).
  - Concrete strategies: `EmailStrategy`, `SmsStrategy`, `SocialStrategy`.
  - Head First: **Duck + FlyBehavior** (ch.1), where `setFlyBehavior()` is our `setStrategy()`.
- **Two more strategies:**
  - [`PaymentMethod`](../../src/main/java/com/resala/payment/PaymentMethod.java#L4) (cash / card / wallet, each with its own `fee()` and `validate()`).
  - [`DistributionPolicy`](../../src/main/java/com/resala/beneficiary/DistributionPolicy.java#L7) (equal / by need / first come).
- **One call:**
  1. Channel dropdown → `AppController` `"setChannel"`.
  2. [`ResalaFacade.setChannel`](../../src/main/java/com/resala/facade/ResalaFacade.java#L622) calls `notifier.setStrategy(new SmsStrategy())`.
  3. Every later `notifier.send()` goes by SMS. The `Notifier` code does not change.
- **Without it:** `if (channel == EMAIL) {...} else if (SMS) {...}` inside `Notifier`, and every new channel means editing it again.
- **Show it:** Users & messages → switch the channel to SMS → send a message → the inbox row says SMS.
- **Likely questions:**
  - *Why an interface and not an abstract class?* The strategies share no code, only the contract.
  - *Who chooses the strategy?* The client (the facade, from the admin's choice). The context only uses it.
  - *Strategy vs State?* See §2.

### Observer — attendees hear about event changes

- **Problem:** when an event changes (date, open, cancelled), every registered person must be told (CR4), and the change must be logged. `EventService` should not know who is listening.
- **Classes:**
  - Subject: [`EventSubject`](../../src/main/java/com/resala/event/EventSubject.java#L4), implemented by [`EventService`](../../src/main/java/com/resala/event/EventService.java#L18), with `registerObserver` / `removeObserver` / `notifyObservers` at L30–L42.
  - Observer: [`EventObserver`](../../src/main/java/com/resala/event/EventObserver.java#L4).
  - Concrete observers: [`AttendeeNotificationObserver`](../../src/main/java/com/resala/event/AttendeeNotificationObserver.java#L10) and [`AuditObserver`](../../src/main/java/com/resala/event/AuditObserver.java#L10).
  - Head First: **WeatherData + displays** (ch.2). Each observer keeps a reference to its subject and registers itself in its constructor, exactly like the book.
- **One call:**
  1. Events → Open → `EventService.openEvent`.
  2. `event.open()` (State) runs.
  3. `saveStatusAndNotify(...)` ([L99](../../src/main/java/com/resala/event/EventService.java#L99)) calls `notifyObservers(event, "Registration is now open.")`.
  4. Each observer's `update()` runs: one messages every attendee, the other writes the audit log.
- **Without it:** `EventService` would call `notifier` and `audit` directly. Adding a third reaction (e.g. a calendar) would mean editing `EventService`.
- **Show it:** as admin, change the date of an event a user registered for → log in as that user → the bell shows a new message. The audit log has a row too.
- **Likely questions:**
  - *Push or pull?* Push: we send the event and the message in `update(event, msg)`.
  - *Where is the second Observer?* MVC: `ResalaFacade` notifies `ModelObserver` (the window) after every change.

### Decorator — receipts with optional parts

- **Problem:** a receipt can have a tax section, a thank-you note, both, or neither. One class per combination would explode.
- **Classes:**
  - Component: [`Receipt`](../../src/main/java/com/resala/donation/Receipt.java#L4) (abstract, `getText()`).
  - Concrete component: [`BasicReceipt`](../../src/main/java/com/resala/donation/BasicReceipt.java#L4).
  - Decorator: [`ReceiptDecorator`](../../src/main/java/com/resala/donation/ReceiptDecorator.java#L7), which **is a** Receipt and **has a** Receipt.
  - Concrete decorators: [`TaxReceiptDecorator`](../../src/main/java/com/resala/donation/TaxReceiptDecorator.java#L3), [`ThankYouReceiptDecorator`](../../src/main/java/com/resala/donation/ThankYouReceiptDecorator.java#L3).
  - Head First: **Beverage + CondimentDecorator** (ch.3); `Mocha(Whip(DarkRoast))` is our `ThankYou(Tax(Basic))`.
- **One call:** [`DonationService.getReceipt`](../../src/main/java/com/resala/donation/DonationService.java#L121):
  1. `receipt = new BasicReceipt(...)`
  2. if tax, then `receipt = new TaxReceiptDecorator(receipt)`
  3. if thanks, then `receipt = new ThankYouReceiptDecorator(receipt)`
  4. `getText()` runs down the chain, and each layer adds its part to the text.
- **Without it:** 4 classes (Basic, Tax, Thanks, TaxAndThanks), and 8 once a third option is added.
- **Show it:** Donations → pick a PAID donation → Receipt → tick tax, untick thanks, then tick both.
- **Likely questions:**
  - *Why does the decorator extend `Receipt`?* So it can stand where a `Receipt` is expected (type matching), as in the book.
  - *Decorator vs inheritance?* Decorators are added at runtime, in any combination.

### Factory Method — online, check and in-kind donations

- **Problem:** three kinds of donation, each built and checked differently, but recording one always follows the same steps.
- **Classes:**
  - Creator: [`DonationCreator`](../../src/main/java/com/resala/donation/DonationCreator.java#L9). `record()` is the fixed part, like `orderPizza()`; `createDonation()` is the factory method.
  - Concrete creators: `OnlineDonationCreator`, `CheckDonationCreator`, `InKindDonationCreator`.
  - Products: `OnlineDonation`, `CheckDonation`, `InKindDonation`.
  - Head First: **PizzaStore.orderPizza() calls createPizza()** (ch.4).
- **One call:**
  1. [`DonationService.recordDonation`](../../src/main/java/com/resala/donation/DonationService.java#L79) picks the creator by type.
  2. `creator.record(data)` checks the donor and the amount.
  3. It then calls `createDonation(data)`, which is the subclass's job.
- **Without it:** a `switch (type)` that does `new OnlineDonation(...)` etc. wherever donations are made.
- **Show it:** Record donation → choose Check → a check number is required; choose In-kind → items and quantity.
- **Likely questions:**
  - *Factory Method vs Simple Factory?* See §2. Ours uses subclasses that override a method, not one class with a `switch`.
  - *Who picks the creator?* `DonationService`, from a map of type → creator. That is the client choosing the store (NY vs Chicago).

### Singleton — one database connection

- **Problem:** the whole app must share one SQLite connection.
- **Classes:** [`DatabaseManager`](../../src/main/java/com/resala/core/DatabaseManager.java#L17):
  - a private constructor
  - a `private static DatabaseManager uniqueInstance`
  - `public static synchronized getInstance()` ([L39](../../src/main/java/com/resala/core/DatabaseManager.java#L39))
  - Head First: **ChocolateBoiler** (ch.5), using the `synchronized` fix from the book.
- **One call:** [`Main.start`](../../src/main/java/com/resala/Main.java) calls `DatabaseManager.getInstance().getConnection()` once and gives it to the facade.
- **Without it:** two parts of the app could open two connections to the same file. With SQLite that can cause "database is locked" errors.
- **Show it:** in the code only.
- **Likely questions:**
  - *Why `synchronized`?* So two threads can't both create an instance. It's the book's first fix.
  - *Isn't `ConfigManager` also a singleton?* Yes, it's a small helper we didn't draw. `DatabaseManager` is the one in the diagram.

### MVC — the window, the controller and the model

- **Classes:**
  - View: `MainWindow` with its pages `AdminView` and `ClientPortalView`.
  - Controller: [`Controller`](../../src/main/java/com/resala/gui/Controller.java#L9) (interface) + [`AppController`](../../src/main/java/com/resala/gui/AppController.java).
  - Model: `ResalaFacade` and the services.
  - The view is a [`ModelObserver`](../../src/main/java/com/resala/gui/ModelObserver.java#L4).
  - Head First: **DJ View** (ch.12).
- **Three patterns inside MVC, as in the book:**
  1. **Strategy:** the view talks to a `Controller` interface, so the controller can be swapped.
  2. **Observer:** after every change the model calls `notifyObservers()` ([L209](../../src/main/java/com/resala/facade/ResalaFacade.java#L209)) → `MainWindow.modelChanged()` refreshes the page.
  3. **Composite:** the JavaFX scene graph (panes inside panes).
- **One call:**
  1. The Donate button calls `ui.ask("donate", ...)`.
  2. `AppController.handle("donate", input)` reads the typed values and calls `facade.donate(...)`.
  3. The model changes and calls `notifyObservers()`.
  4. The window redraws.
- **Show it:** record a donation; the Dashboard totals update without pressing refresh.
- **Likely questions:**
  - *Does the controller have business rules?* No. It only turns typed text into values and picks the facade method; the rules are in the services.
  - *Who wires M, V and C?* `Main.start()`.

### Facade — one door into the system

- **Problem:** the GUI would otherwise have to know ~10 services, the command manager, the payment gateway and the notifier, and call them in the right order.
- **Classes:** [`ResalaFacade`](../../src/main/java/com/resala/facade/ResalaFacade.java#L82). Its constructor builds and wires every subsystem.
  - Head First: **HomeTheaterFacade** (ch.7). `watchMovie()` turns on 6 devices; our `donate()` runs a command, a factory, a notifier and the observers.
- **One call:** [`donate`](../../src/main/java/com/resala/facade/ResalaFacade.java#L109):
  1. checks the donor belongs to the user
  2. `new RecordDonationCommand`
  3. `commands.run(cmd)`
  4. `notifyObservers()`
- **Without it:** `AppController` would hold all the services and repeat the same order of calls in many places.
- **Likely questions:**
  - *Isn't it a god class?* It holds no business rules. Each method is a few lines that hand the work to a service. Rules stay in the services, which can still be used directly (the tests do).
  - *Facade vs Adapter?* See §2.
  - *Principle?* Least knowledge: the GUI talks to one friend.

### Adapter — the payment provider

- **Problem:** our code wants `charge(amount, method)` returning true/false. The provider's API is `makePayment(cents, code)` and returns a text such as `"APPROVED:..."`.
- **Classes:**
  - Target: [`PaymentGateway`](../../src/main/java/com/resala/payment/PaymentGateway.java#L4).
  - Adapter: [`FakePaymentGatewayAdapter`](../../src/main/java/com/resala/payment/FakePaymentGatewayAdapter.java#L6), which implements the target and **has** the adaptee.
  - Adaptee: [`FakePaymentProvider`](../../src/main/java/com/resala/payment/FakePaymentProvider.java#L7).
  - Head First: **TurkeyAdapter** (ch.7), an object adapter (composition).
- **One call:** `PaymentService.pay` ([L55](../../src/main/java/com/resala/payment/PaymentService.java#L55)) calls `gateway.charge(amount + fee, ...)`. The adapter converts pounds to piastres, calls `provider.makePayment`, and turns `"APPROVED..."` into `true`.
- **Without it:** `PaymentService` would know the provider's piastres and reply strings. Changing provider would mean rewriting `PaymentService`.
- **Show it:** as `user`, donate online → pay by card → PAID. A huge amount is declined by the provider.
- **Likely questions:**
  - *Object or class adapter?* Object adapter (composition), as in the book. Java has no multiple inheritance of classes.
  - *Swap to a real provider?* Write one new adapter class. `PaymentService` doesn't change.

### Template Method — the three reports

- **Problem:** every report has the same shape (header, title, body, totals, footer). Only the title and the body differ.
- **Classes:**
  - [`ReportGenerator`](../../src/main/java/com/resala/report/ReportGenerator.java#L10):
    - `generate()` is **final** ([L12](../../src/main/java/com/resala/report/ReportGenerator.java#L12)) and is the template method.
    - `title()` and `body()` are abstract.
    - `includeTotals()` is a **hook** ([L38](../../src/main/java/com/resala/report/ReportGenerator.java#L38)).
  - Subclasses: `DonationReport`, `VolunteerReport` (overrides the hook to hide totals), `ImpactReport`.
  - Head First: **CaffeineBeverage.prepareRecipe()** with the `customerWantsCondiments()` hook (ch.8).
- **One call:** Dashboard → Volunteer report → [`facade.report("VOLUNTEERS")`](../../src/main/java/com/resala/facade/ResalaFacade.java#L152) → `new VolunteerReport(...).generate()`.
- **Without it:** 3 copies of the header, footer and layout code.
- **Show it:** open the Donation report, then the Volunteer report. The frame is the same, and the volunteer one has no totals block (the hook).
- **Likely questions:**
  - *Why `final`?* So subclasses can't change the order of the steps.
  - *Hook vs abstract method?* A hook has a default; subclasses may override it.
  - *Hollywood principle?* "Don't call us, we'll call you": the base class calls the subclass's steps.

### State — the event lifecycle

- **Problem:** what you can do with an event depends on where it is in its life: Planned → Open → Ongoing → Completed. Registering is allowed only when Open, and starting only from Open.
- **Classes:**
  - Context: [`Event`](../../src/main/java/com/resala/event/Event.java#L11). It holds **one object per state** plus the current state, and `open()` / `start()` / `complete()` / `register()` hand the call to the current state.
  - State: [`EventState`](../../src/main/java/com/resala/event/EventState.java#L7).
  - Concrete states: [`PlannedState`](../../src/main/java/com/resala/event/PlannedState.java#L3), `OpenState`, `OngoingState`, `CompletedState`. Each keeps a reference to the event and moves it on with `event.setState(event.getOpenState())`.
  - Head First: **GumballMachine** (ch.10), the same shape.
- **One call:**
  1. Events → Open → `EventService.openEvent` calls `event.open()`.
  2. `PlannedState.open()` calls `event.setState(event.getOpenState())`.
  3. The service saves the state name and notifies the observers.
  4. Pressing Open again → `OpenState.open()` throws "The event is already open."
- **Without it:** a `switch (status)` in every method of `Event`, repeated for each action.
- **Show it:** Events → pick a Planned event → Start: "Open the event for registration before starting it." Then Open, Start, Complete. Registering on a completed event: "Registration closed: the event is over."
- **Likely questions:**
  - *Why not just a status string?* The string is only how it's stored. The rules live in the state classes, so adding a state such as "Cancelled" adds one class instead of editing every `switch`.
  - *Who changes the state?* The state objects themselves, as in GumballMachine.
  - *State vs Strategy?* See §2.

### Command — undo

- **Problem:** the admin must be able to undo the last data entry (record donation, assign volunteer, give aid).
- **Classes:**
  - Invoker: [`CommandManager`](../../src/main/java/com/resala/command/CommandManager.java#L6), which keeps a stack.
  - Command: `Command` (`execute()`, `undo()`, `describe()`).
  - Concrete commands: [`RecordDonationCommand`](../../src/main/java/com/resala/command/RecordDonationCommand.java#L8), `AssignVolunteerCommand`, `RecordDistributionCommand`.
  - Receivers: `DonationService`, `VolunteerService`, `BeneficiaryService`.
  - Client: `ResalaFacade`.
  - Head First: **RemoteControl + LightOnCommand → Light** (ch.6), with undo.
- **One call:**
  1. `donate()` builds a `RecordDonationCommand(donations, type, data)`.
  2. `commands.run(cmd)` calls `cmd.execute()`, which calls `donations.recordDonation(...)`, and the command is pushed on the stack.
  3. Undo: `commands.undo()` pops the command and calls `cmd.undo()`, which deletes the donation.
- **Rules we chose:**
  - Only data entry can be undone; payments and messages already sent cannot (DESIGN.md decision 4).
  - The undo list is cleared at each login, so nobody can undo someone else's work.
- **Show it:** Donations → Record donation → the Undo icon in the header has the tooltip "Undo: record donation #N" → click it → it's gone.
- **Likely questions:**
  - *Where's the invoker?* `CommandManager`.
  - *Why a stack?* The most recent command is undone first.
  - *Why can't a payment be undone?* The money has already been charged, and that would be a refund.

### Proxy — only admins reach the admin service

- **Problem:** user management, lookup tables and the audit log are admin-only. The check must happen in one place, not on every screen.
- **Classes:**
  - Subject: [`AdminService`](../../src/main/java/com/resala/admin/AdminService.java#L8).
  - Proxy: [`AdminServiceProxy`](../../src/main/java/com/resala/admin/AdminServiceProxy.java#L14), which runs `checkAdmin()` and then passes the call to the real service.
  - Real subject: `RealAdminService`.
  - Head First: the **protection proxy** (ch.11, the PersonBean example).
- **One call:**
  1. Lookup tables → Add → `facade.addLookup`.
  2. `admin.addLookup` (the proxy) runs `checkAdmin()`: `session.isAdmin()`, otherwise `AuthException`.
  3. `real.addLookup` saves it and writes the audit log.
- **Without it:** every admin method in `RealAdminService` would start with the same role check, or the GUI would be the only guard.
- **Show it:**
  - Log in as `user`: there are no admin pages.
  - In code, `AdminProxyTest` shows a USER calling the service directly and being refused.
  - The audit log records who made each change (the user id is stored; the page shows what happened).
- **Likely questions:**
  - *Proxy vs Decorator?* See §2.
  - *Why the same interface?* So the facade can't tell, and doesn't need to know, that it is talking to a proxy.

---

## 2. Comparisons the Dr likes to ask

| Pair | Same | Different |
|---|---|---|
| **Strategy vs State** | Same class diagram: a context holding an interface | Strategy: the **client** picks the behaviour, and it rarely changes. State: the **states themselves** switch the context from one to the next as things happen |
| **Decorator vs Proxy** | Both wrap an object with the same interface | Decorator **adds** behaviour (the tax section), and you stack several. Proxy **controls access** (admin only) and there is usually one |
| **Adapter vs Facade** | Both wrap other classes | Adapter **converts** one interface to another one that is expected (`charge` → `makePayment`). Facade **simplifies** many classes into one easy interface |
| **Adapter vs Decorator** | Both wrap | An adapter changes the interface; a decorator keeps the same interface and adds behaviour |
| **Factory Method vs Simple Factory** | Both create objects | Simple factory: one class with a `switch`. Factory method: an abstract method, and subclasses decide which class to create |
| **Observer (events) vs Observer (MVC)** | Same pattern | Events: `EventService` tells the attendees and the audit log. MVC: `ResalaFacade` tells the window to redraw |
| **Command vs Strategy** | Both are objects with one main method | A command is a **request** saved to run or undo later. A strategy is a **way of doing** something, used right now |

---

## 3. Principles you can name

| Principle | Where |
|---|---|
| Encapsulate what varies | the channel, payment method, split policy, receipt parts and event state are each in their own classes |
| Program to an interface | `NotificationStrategy`, `PaymentGateway`, `AdminService`, `Controller`, `EventObserver` |
| Favour composition over inheritance | `Notifier` has a strategy; decorators have a receipt; the adapter has a provider |
| Open/closed | new channel = new class; new receipt part = new decorator; new report = new subclass |
| Loose coupling | `EventService` doesn't know who observes it |
| Least knowledge | the GUI only knows `ResalaFacade` |
| Hollywood principle | `ReportGenerator.generate()` calls the subclass steps |
| Single responsibility | one service per module; `AppController` only translates input |

---

## 4. Five-minute demo script

1. **Login as `admin` / `admin`** → Dashboard. *MVC + Facade:* the numbers come from the model through one facade.
2. **Dashboard → Donation report, then Volunteer report.** *Template Method:* same frame; the volunteer report has no totals (the hook).
3. **Donations → Record donation → Check, 500.** *Factory Method:* a check number is required. The donor gets a thank-you.
4. **The Undo icon → undo it.** *Command.*
5. **Donations → a PAID donation → Receipt → tick tax + thanks.** *Decorator.*
6. **Events → New event (date next week) → Start.** *State:* "Open the event for registration before starting it." **Then Open.** Leave it open.
7. **Users & messages → channel SMS → send a message to `user`.** *Strategy* (and CR7).
8. **Lookup tables → add a skill → the Audit log shows it.** *Proxy* (admin only) + CRUD lookups.
9. **Logout → login as `user` / `user`** → *User control panel.* Register for the open event. Donate online → pay by card. *Adapter + Strategy (payment method) + Payment module.*
10. **Back as admin → Events → change the event date.** *Observer* (CR4). Then Start → Complete (*State* again). **As `user`, the bell shows the date-change message.**

Before the demo: delete `data/resala-phase2.db` for a clean database. If you want messages to go out for real, set `RESEND_API_KEY`; without it, email is skipped quietly and the inbox still gets the message.

---

## 5. Known limits (say them before the Dr finds them)

- **Passwords are stored as plain text** (`SimplePasswordHasher`). It's a demo, and the hasher is one class to replace.
- **The payment gateway is fake.** That is exactly what the Adapter is for: a real provider means one new adapter.
- **Email is real but optional** (Resend API, on a background thread). SMS and social media print to the console.
- **One logged-in user at a time** (a desktop app, one `SessionManager`).
- **Iterator was removed.** Donations are read with plain SQL like everything else (see the warning in §0).
