# Resala Charity — Class Diagrams

Start with **one integrated system diagram**, then use the smaller canonical
pattern diagrams and connected workflows as supporting detail.

- Drawable source: [`class-diagram.puml`](class-diagram.puml)
- Rendered image: [`class-diagrams.png`](class-diagrams.png)

Only important fields and methods are shown. Getters, setters, DTOs, exception
classes, and SQLite implementation details are intentionally omitted.

## UML notation

```text
Interface <|.. Class    implements (dashed line, empty triangle)
Parent   <|-- Child     extends (solid line, empty triangle)
A --> B                 A uses B
A ..> B                 A creates or temporarily depends on B
A o-- B                 A keeps a collection of B

+ public    - private    # protected    {static} static
```

## Diagram checklist

| Diagram | Main relationship to preserve |
|---|---|
| Integrated System | The whole wiring map: UI, facade, authentication, services, patterns, admin, and core |
| Domain Model | Correct multiplicities between donors, donations, events, volunteers, and beneficiaries |
| Authentication | Login creates a session; the account determines the role; role determines the home screen |
| Core + Singleton | `Main` wires the application; `DatabaseManager` has a private constructor and static instance |
| Factory Method | Creator subclasses override `createDonation()` and return the common `Donation` product |
| Decorator | `ReceiptDecorator` implements `Receipt` and wraps another `Receipt` |
| Observer | `EventService` maintains `EventObserver` subscribers and notifies them |
| Strategy | `Notifier` delegates to a replaceable `NotificationStrategy` |
| Command | Commands implement `execute()/undo()` and call their service receiver |
| Adapter | `PaymentService` uses `PaymentGateway`; the adapter translates the provider API |
| Template Method | `ReportGenerator.generate()` fixes the algorithm order; subclasses implement varying steps |
| Iterator | `DonationHistory` creates independent iterators; each iterator owns its position |
| State | `Event` delegates behavior to `DraftState`, `OpenState`, or `ClosedState` |
| Proxy | Proxy and real service implement `AdminService`; proxy checks ADMIN before delegating |
| Online Donation Workflow | Command → donation service → factory → payment adapter → transaction → receipt decorators |
| Event Notification Workflow | Event/state change → observers → notifier → communication strategy + audit log |
| Admin Operation Workflow | Login/session → role routing → facade → admin proxy → account service → user repository |

## Integrated system relationships

The first diagram is the main class diagram. It shows the relationships that the
separate pattern diagrams cannot show on their own:

```text
JavaFXView → AppController → ResalaFacade
AppController → NavigationController → Role

ResalaFacade → AuthService → SessionManager → Session → User → Role

ResalaFacade → DonationService
DonationService → DonationCreator
DonationService → DonationCollection → DonationIterator
DonationService → Receipt

ResalaFacade → PaymentService
PaymentService → PaymentGateway ← FakeGatewayAdapter → FakePaymentProvider
PaymentService → TransactionManager → DatabaseManager
PaymentService → DonationService

ResalaFacade → EventService
EventService → Event → EventState
EventService → EventObserver ← AttendeeNotificationObserver
AttendeeNotificationObserver → Notifier → NotificationStrategy

ResalaFacade → AdminService
AdminService ← AdminServiceProxy → RealAdminService
AdminServiceProxy → SessionManager
RealAdminService → AccountService
RealAdminService → LookupService

ResalaFacade → CommandManager → Command ← RecordDonationCommand
RecordDonationCommand → DonationService
```

`PaymentGateway ← FakeGatewayAdapter` and `Command ← RecordDonationCommand` are
implementation relationships in the actual UML diagram. The ASCII arrows above
only summarize the wiring; use the PlantUML diagram for exact arrow direction.

## Domain relationships

```text
Donor "1" ----------- "0..*" Donation
Donation "1" -------- "0..1" Payment
Volunteer "0..*" ---- "0..*" Skill
Volunteer "1" ------- "0..*" EventRegistration
Event "1" ----------- "0..*" EventRegistration
Event "0..*" --------> "1" EventType
Beneficiary "0..*" --> "1" NeedType
Beneficiary "1" ----- "0..*" Distribution
Distribution "0..*" -> "0..1" Donation
```

`Payment` is optional because check and in-kind donations do not require an
online gateway payment. A distribution may optionally identify its source donation.

## Authentication and account relationships

```text
LoginView → LoginController → AuthService → UserRepository
                                      ├──> PasswordHasher
                                      └──> SessionManager → Session → User → Role

AccountService → UserRepository
AccountService → PasswordHasher

LoginController → NavigationController → Role
```

Important rules:

- There is **no role dropdown** on the login screen.
- `AuthService` verifies the account, then `SessionManager` stores the session.
- `NavigationController` uses the authenticated role to open the appropriate home.
- Public registration is only for DONOR and VOLUNTEER accounts.
- ADMIN creates STAFF and other ADMIN accounts.
- Password hashes and salts remain in persistence and never appear in views.
- DONOR and VOLUNTEER users link to their own domain profile.

## Pattern correctness notes

### Factory Method

Do not replace the creator hierarchy with one static `switch` factory. That would
be a Simple Factory idiom, not the canonical Factory Method structure shown here.

### Decorator

Every decorator implements the same `Receipt` interface as `BasicReceipt` and
holds exactly one wrapped `Receipt`. This allows runtime composition such as tax
+ thank-you + basic receipt.

### Iterator

Do not replace the diagram with a stream, SQL query, or `list.iterator()` call.
`DonationCollection` and `DonationIterator` are abstractions, and concrete
iterators maintain independent traversal state.

### Facade and Proxy

`ResalaFacade` simplifies access to the subsystem. `AdminServiceProxy` controls
access to admin operations. They have different purposes and must remain separate.

### State

`DraftState`, `OpenState`, and `ClosedState` contain the state-specific behavior.
`Event` delegates to them; it does not repeatedly branch on a status enum.

### Singleton

The local application has one `DatabaseManager`. If the application is later
deployed for multiple external users, that manager owns a shared connection pool,
not one shared JDBC connection.

## Suggested drawing order

1. Integrated System
2. Domain Model
3. Authentication
4. Core + Singleton
5. Factory Method and Decorator
6. Observer and Strategy
7. Command and Adapter
8. Template Method and Iterator
9. State and Proxy
10. Online Donation, Event Notification, and Admin Operation workflows

Keep each pattern labelled with its name and its canonical participants. This
makes the grading evidence easy to find, while the integrated diagram and
workflows show that the patterns belong to one working application.
