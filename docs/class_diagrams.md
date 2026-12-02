# Ok so now let us plan the class diagram with mermaid code one module at a time Non-Profit Charity Management System — UML Class Diagrams

**Course:** CSE336 (Spring 2026)

**Format:** Mermaid UML Class Diagrams (renders directly in GitHub, VS Code, and Markdown viewers)

**Patterns Included:** Strictly the 13 patterns from the course specification (no extra patterns).

> **Note on Flagged Patterns:** **Proxy** (`core/`), **Template Method** (`donation/`), and **Iterator** (`volunteer/`) are marked as **\[FLAGGED: Not Covered Yet\]** because they have not been taught in lectures yet. They are kept in the diagrams as planned Phase 2 placeholders; until covered, use simple interim code in the controllers.

## Module 1: Core, Auth & Lookup Tables (`core/`)

**Owner:** Member 1

**Patterns:** Singleton (Phase 1), MVC (Phase 1), Proxy (Phase 2 — **\[FLAGGED: Not Covered Yet\]**)

```
classDiagram
    class DatabaseConnection {
        -static DatabaseConnection instance
        -Connection connection
        -DatabaseConnection()
        +static getInstance() DatabaseConnection
        +getConnection() Connection
        +initTables() void
    }

    class User {
        -int id
        -String username
        -String password
        -String role
        -String fullName
        -String email
        -String phone
        +getId() int
        +getRole() String
        +isAdmin() boolean
    }

    class LookupItem {
        -int id
        -String category
        -String name
        +getId() int
        +getCategory() String
        +getName() String
    }

    class AdminAction {
        <<interface>>
        <<FLAGGED: Proxy>>
        +execute(String actionName, Runnable task) boolean
    }

    class RealAdminAction {
        <<FLAGGED: Proxy>>
        +execute(String actionName, Runnable task) boolean
    }

    class AdminActionProxy {
        <<FLAGGED: Proxy>>
        -User currentUser
        -RealAdminAction realAction
        +AdminActionProxy(User user)
        +execute(String actionName, Runnable task) boolean
    }

    class LoginView {
        -TextField usernameField
        -PasswordField passwordField
        -Button loginButton
        +getRoot() VBox
    }

    class MainWindow {
        -User currentUser
        -TabPane tabPane
        +show(Stage stage) void
        +loadRoleTabs() void
    }

    class LookupView {
        -TableView~LookupItem~ table
        -ComboBox~String~ categoryBox
        -TextField nameField
        +getRoot() VBox
    }

    class LookupController {
        -LookupView view
        -AdminAction adminProxy
        +loadItems(String category) List~LookupItem~
        +addItem(String category, String name) void
        +updateItem(int id, String newName) void
        +deleteItem(int id) void
    }

    AdminAction <|.. RealAdminAction : implements
    AdminAction <|.. AdminActionProxy : implements
    AdminActionProxy --> RealAdminAction : delegates
    AdminActionProxy --> User : checks role
    LookupController --> LookupView : updates
    LookupController --> DatabaseConnection : queries
    LookupController --> AdminAction : uses
    LookupController --> LookupItem : manages
    MainWindow --> User : uses

```

## Module 6: Communication Module (`communication/`)

**Owner:** Member 6

**Patterns:** Strategy (Phase 1), Adapter (Phase 2), MVC

```
classDiagram
    class NotificationStrategy {
        <<interface>>
        +send(int recipientId, String message) void
    }

    class EmailStrategy {
        +send(int recipientId, String message) void
    }

    class SmsStrategy {
        +send(int recipientId, String message) void
    }

    class ExternalSocialApi {
        +postPublicUpdate(String handle, String text) void
    }

    class SocialMediaAdapter {
        -ExternalSocialApi socialApi
        +SocialMediaAdapter(ExternalSocialApi api)
        +send(int recipientId, String message) void
    }

    class NotificationContext {
        -NotificationStrategy strategy
        +setStrategy(NotificationStrategy strategy) void
        +notifyUser(int recipientId, String message) void
    }

    class CommunicationView {
        -ComboBox~String~ channelBox
        -TextArea messageArea
        -TableView~String~ inboxTable
        +getRoot() VBox
    }

    class CommunicationController {
        -CommunicationView view
        -NotificationContext context
        +sendNotification(int recipientId, String channel, String msg) void
        +loadUserInbox(int userId) List~String~
    }

    NotificationStrategy <|.. EmailStrategy : implements
    NotificationStrategy <|.. SmsStrategy : implements
    NotificationStrategy <|.. SocialMediaAdapter : implements
    SocialMediaAdapter --> ExternalSocialApi : adapts
    NotificationContext --> NotificationStrategy : uses
    CommunicationController --> NotificationContext : calls
    CommunicationController --> CommunicationView : updates

```

## Module 7: Payment Module (`payment/`)

**Owner:** Cross-cutting (wired in `Main` / `GuiMain`)

**Patterns:** Strategy (`PaymentMethod`), Adapter (`FakePaymentGatewayAdapter`), Command (`PaymentCommand`), State (`PaymentStatus`)

```
classDiagram
    class Payment {
        -long id
        -String payerType
        -long payerId
        -long amountMinor
        -long feeMinor
        -String currency
        -String paymentMethodCode
        -String idempotencyKey
        -PaymentStatus status
        -String referenceType
        -Long referenceId
        -PaymentError failureReason
        -String failureMessage
        -String notes
        -Instant createdAt
        -Instant updatedAt
        -Instant paidAt
        +static createPending(...) Payment
        +static restore(...) Payment
        +markPaid(String referenceType, long referenceId) void
        +attachReference(String referenceType, long referenceId) void
        +markFailed(PaymentError reason, String message) void
        +isPaid() boolean
    }

    class PaymentService {
        -Connection conn
        -PaymentGateway gateway
        -TransactionManager tx
        -PaymentSettlement settlement
        +PaymentService(Connection, PaymentGateway, TransactionManager, PaymentSettlement)
        +pay(PaymentRequest) PaymentOutcome
        +get(long paymentId) Payment
        +listPayments() List~Payment~
        +availableMethods() List~PaymentMethod~
    }

    class PaymentGateway {
        <<interface>>
        +List~PaymentMethod~ getAvailableMethods()
        +GatewayResult charge(PaymentCommand command)
    }

    class FakePaymentGatewayAdapter {
        -FakePaymentProvider provider
        +FakePaymentGatewayAdapter(FakePaymentProvider provider)
        +getAvailableMethods() List~PaymentMethod~
        +charge(PaymentCommand) GatewayResult
    }

    class FakePaymentProvider {
        +List~PaymentMethod~ availableMethods()
        +ProviderTxn makePayment(String idempotencyKey, long cents, PaymentMethod method, String currency, String token) ProviderTxn
    }

    class PaymentMethod {
        <<interface>>
        +String code()
        +String displayName()
        +double feeRate()
        +void validate(PaymentCommand cmd)
        +boolean requiresToken()
        +String tokenize(PaymentInstrument instrument)
    }

    class CashPaymentMethod {
        +double feeRate() 0.0
    }

    class CardPaymentMethod {
        +double feeRate() 0.0275
        +boolean requiresToken() true
    }

    class WalletPaymentMethod {
        +double feeRate() 0.015
        +boolean requiresToken() true
    }

    class PaymentRequest {
        <<record>>
        +String idempotencyKey
        +String payerType
        +long payerId
        +long amountMinor
        +String currency
        +PaymentMethod paymentMethod
        +String paymentToken
        +String description
        +String notes
    }

    class PaymentCommand {
        <<record>>
        +String idempotencyKey
        +long amountMinor
        +String currency
        +PaymentMethod paymentMethod
        +String token
        +String description
    }

    class PaymentOutcome {
        <<record>>
        +long paymentId
        +PaymentStatus status
        +Long referenceId
        +String message
        +PaymentError error
        +boolean isPaid()
        +boolean canRetry()
    }

    class PaymentStatus {
        <<enum>>
        PENDING, PAID, FAILED
        +boolean canTransitionTo(PaymentStatus next)
    }

    class PaymentError {
        <<enum>>
        INVALID_AMOUNT, INVALID_CURRENCY, IDEMPOTENCY_CONFLICT,
        INVALID_STATE, AMOUNT_MISMATCH, PERSISTENCE_FAILURE,
        PROVIDER_DECLINED, PROVIDER_TIMEOUT, PROVIDER_UNAVAILABLE
    }

    class PaymentException {
        -PaymentError error
        -Long paymentId
        +PaymentError error()
        +Long paymentId()
    }

    class GatewayResult {
        <<record>>
        +boolean approved
        +long amountMinor
        +String currency
        +String message
        +PaymentError failureReason
    }

    class PaymentInstrument {
        <<interface>>
    }

    class CardDetails {
        <<record>>
        +String holder
        +String number
        +String expiry
        +String cvv
        +String last4()
    }

    class WalletDetails {
        <<record>>
        +String phone
        +String digits()
        +String last4()
    }

    class PaymentMethods {
        <<factory>>
        +static PaymentMethod fromCode(String code) PaymentMethod
        +static List~PaymentMethod~ all() List~PaymentMethod~
    }

    class PaymentSettlement {
        <<interface>>
        +String referenceType()
        +long settle(Payment payment)
        +void afterCommit(Payment payment, long recordId)
    }

    class DonationPaymentSettlement {
        -DonationService donations
        +DonationPaymentSettlement(DonationService donations)
        +String referenceType() "DONATION"
        +long settle(Payment payment) long
        +void afterCommit(Payment payment, long recordId) void
    }

    class TransactionManager {
        -Connection connection
        +<T> T inTransaction(Supplier<T> work) T
    }

    PaymentMethod <|.. CashPaymentMethod : implements
    PaymentMethod <|.. CardPaymentMethod : implements
    PaymentMethod <|.. WalletPaymentMethod : implements
    PaymentGateway <|.. FakePaymentGatewayAdapter : implements
    FakePaymentGatewayAdapter --> FakePaymentProvider : adapts
    FakePaymentProvider ..> PaymentMethod : returns methods
    PaymentService --> PaymentGateway : uses
    PaymentService --> TransactionManager : uses
    PaymentService --> PaymentSettlement : uses
    PaymentService --> Payment : creates/manages
    PaymentService ..> PaymentOutcome : returns
    Payment --> PaymentStatus : state
    PaymentStatus --> PaymentStatus : transitions
    PaymentMethod ..> PaymentInstrument : tokenizes
    CardDetails ..> PaymentInstrument : implements
    WalletDetails ..> PaymentInstrument : implements
    PaymentCommand ..> PaymentMethod : carries
    PaymentRequest ..> PaymentCommand : converts to
    DonationPaymentSettlement ..> PaymentSettlement : implements
    DonationPaymentSettlement --> DonationService : settles into donation
    TransactionManager --> Connection : manages

```

## Module 2: Donation Management (`donation/`)

**Owner:** Member 2

**Patterns:** Factory (Phase 1), Decorator (Phase 1), Template Method (Phase 2 — **\[FLAGGED: Not Covered Yet\]**), MVC

```
classDiagram
    class Donation {
        <<abstract>>
        #int id
        #int donorId
        #double amount
        #String method
        #int typeId
        #String date
        +getDetails() String
        +getAmount() double
    }

    class OnlineDonation {
        -String transactionRef
        +getDetails() String
    }

    class CheckDonation {
        -String checkNumber
        +getDetails() String
    }

    class InKindDonation {
        -String itemDescription
        +getDetails() String
    }

    class DonationFactory {
        +static createDonation(String method, int donorId, double amount, int typeId, String extra) Donation
    }

    class Receipt {
        <<interface>>
        +generate() String
    }

    class BasicReceipt {
        -Donation donation
        +BasicReceipt(Donation donation)
        +generate() String
    }

    class ReceiptDecorator {
        <<abstract>>
        #Receipt wrappedReceipt
        +ReceiptDecorator(Receipt receipt)
        +generate() String
    }

    class TaxInfoDecorator {
        +generate() String
    }

    class ThankYouNoteDecorator {
        +generate() String
    }

    class DonationProcessor {
        <<abstract>>
        <<FLAGGED: Template Method>>
        +final process(Donation donation) String
        #validate(Donation donation) boolean
        #saveToDatabase(Donation donation) void
        #buildReceipt(Donation donation) Receipt
    }

    class StandardDonationProcessor {
        <<FLAGGED: Template Method>>
        #validate(Donation donation) boolean
        #saveToDatabase(Donation donation) void
        #buildReceipt(Donation donation) Receipt
    }

    class DonationView {
        -TextField amountField
        -ComboBox~String~ methodBox
        -TableView~Donation~ donationTable
        +getRoot() VBox
    }

    class DonationController {
        -DonationView view
        -DonationProcessor processor
        +submitDonation(int donorId, String method, double amount, int typeId, String extra) String
        +loadDonations() List~Donation~
    }

    Donation <|-- OnlineDonation
    Donation <|-- CheckDonation
    Donation <|-- InKindDonation
    DonationFactory ..> Donation : creates

    Receipt <|.. BasicReceipt
    Receipt <|.. ReceiptDecorator
    ReceiptDecorator <|-- TaxInfoDecorator
    ReceiptDecorator <|-- ThankYouNoteDecorator
    ReceiptDecorator --> Receipt : wraps

    DonationProcessor <|-- StandardDonationProcessor
    DonationProcessor ..> Donation : processes
    DonationProcessor ..> Receipt : builds

    DonationController --> DonationFactory : uses
    DonationController --> DonationProcessor : calls
    DonationController --> DonationView : updates

```

## Module 3: Volunteer Management (`volunteer/`)

**Owner:** Member 3

**Patterns:** Command (Phase 2), Iterator (Phase 2 — **\[FLAGGED: Not Covered Yet\]**), MVC

```
classDiagram
    class Volunteer {
        -int id
        -int userId
        -String skills
        -String availability
        -int totalHours
        +getId() int
        +getSkills() String
        +getTotalHours() int
        +generateCertificateText() String
    }

    class VolunteerIterator {
        <<interface>>
        <<FLAGGED: Iterator>>
        +hasNext() boolean
        +next() Volunteer
    }

    class VolunteerCollection {
        <<FLAGGED: Iterator>>
        -List~Volunteer~ volunteers
        +addVolunteer(Volunteer v) void
        +createSkillIterator(String skillFilter) VolunteerIterator
    }

    class SkillFilterIterator {
        <<FLAGGED: Iterator>>
        -List~Volunteer~ list
        -String skillFilter
        -int position
        +hasNext() boolean
        +next() Volunteer
    }

    class VolunteerCommand {
        <<interface>>
        +execute() void
        +undo() void
    }

    class AssignTaskCommand {
        -int volunteerId
        -String taskName
        -int createdTaskId
        +execute() void
        +undo() void
    }

    class LogHoursCommand {
        -int volunteerId
        -int taskId
        -int hours
        +execute() void
        +undo() void
    }

    class CommandInvoker {
        -Stack~VolunteerCommand~ history
        +runCommand(VolunteerCommand cmd) void
        +undoLast() void
    }

    class VolunteerView {
        -TableView~Volunteer~ volunteerTable
        -TextField skillFilterField
        -Button undoButton
        +getRoot() VBox
    }

    class VolunteerController {
        -VolunteerView view
        -CommandInvoker invoker
        -VolunteerCollection collection
        +assignTask(int volunteerId, String taskName) void
        +logHours(int volunteerId, int taskId, int hours) void
        +undoLastAction() void
        +filterBySkill(String skill) List~Volunteer~
    }

    VolunteerIterator <|.. SkillFilterIterator
    VolunteerCollection --> Volunteer : stores
    VolunteerCollection ..> SkillFilterIterator : creates

    VolunteerCommand <|.. AssignTaskCommand
    VolunteerCommand <|.. LogHoursCommand
    CommandInvoker --> VolunteerCommand : executes/undoes

    VolunteerController --> CommandInvoker : uses
    VolunteerController --> VolunteerCollection : iterates
    VolunteerController --> VolunteerView : updates

```

## Module 4: Event Management (`event/`)

**Owner:** Member 4

**Patterns:** Observer (Phase 1), State (Phase 2), MVC

```
classDiagram
    class EventObserver {
        <<interface>>
        +update(String eventTitle, String message) void
    }

    class AttendeeObserver {
        -int userId
        -NotificationContext notifier
        +AttendeeObserver(int userId, NotificationContext notifier)
        +update(String eventTitle, String message) void
    }

    class EventSubject {
        <<interface>>
        +attach(EventObserver observer) void
        +detach(EventObserver observer) void
        +notifyObservers(String message) void
    }

    class EventState {
        <<interface>>
        +next(Event event) void
        +canRegister() boolean
        +getStateName() String
    }

    class PlannedState {
        +next(Event event) void
        +canRegister() boolean
        +getStateName() String
    }

    class OpenState {
        +next(Event event) void
        +canRegister() boolean
        +getStateName() String
    }

    class OngoingState {
        +next(Event event) void
        +canRegister() boolean
        +getStateName() String
    }

    class CompletedState {
        +next(Event event) void
        +canRegister() boolean
        +getStateName() String
    }

    class Event {
        -int id
        -String title
        -int typeId
        -String eventDate
        -EventState state
        -List~EventObserver~ observers
        +setState(EventState state) void
        +advanceState() void
        +attach(EventObserver observer) void
        +detach(EventObserver observer) void
        +notifyObservers(String message) void
    }

    class EventView {
        -TableView~Event~ eventTable
        -Button registerButton
        -Button advanceStateButton
        +getRoot() VBox
    }

    class EventController {
        -EventView view
        +createEvent(String title, int typeId, String date) void
        +registerUser(int eventId, int userId) String
        +markAttendance(int registrationId, boolean attended) void
        +advanceEventState(Event event) void
    }

    EventObserver <|.. AttendeeObserver
    EventSubject <|.. Event
    Event --> EventObserver : notifies

    EventState <|.. PlannedState
    EventState <|.. OpenState
    EventState <|.. OngoingState
    EventState <|.. CompletedState
    Event --> EventState : delegates

    EventController --> Event : manages
    EventController --> EventView : updates

```

## Module 5: Beneficiary Management (`beneficiary/`)

**Owner:** Member 5

**Patterns:** Façade (Phase 2), MVC

```
classDiagram
    class Beneficiary {
        -int id
        -int userId
        -int needId
        -String status
        -String impactNotes
        +getId() int
        +getUserId() int
        +getStatus() String
        +setImpactNotes(String notes) void
    }

    class AidDistribution {
        -int id
        -int beneficiaryId
        -int donationId
        -String description
        -String date
        +getDescription() String
    }

    class AidDistributionFacade {
        -NotificationContext notifier
        +AidDistributionFacade(NotificationContext notifier)
        +distributeAid(int beneficiaryId, int donationId, String description) boolean
        +recordImpact(int beneficiaryId, String impactNotes) void
    }

    class BeneficiaryView {
        -TableView~Beneficiary~ beneficiaryTable
        -TextField descriptionField
        -TextArea impactNotesArea
        +getRoot() VBox
    }

    class BeneficiaryController {
        -BeneficiaryView view
        -AidDistributionFacade facade
        +addBeneficiary(int userId, int needId) void
        +assignAid(int beneficiaryId, int donationId, String desc) void
        +updateImpact(int beneficiaryId, String notes) void
    }

    AidDistributionFacade ..> Beneficiary : updates
    AidDistributionFacade ..> AidDistribution : creates
    BeneficiaryController --> AidDistributionFacade : calls
    BeneficiaryController --> BeneficiaryView : updates

```

## Master Cross-Module Integration Overview (For Member 3)

Shows how the 6 packages connect without circular dependencies:

```
classDiagram
    class CoreModule["core/ (Singleton, MVC, Proxy [FLAGGED])"]
    class CommModule["communication/ (Strategy, Adapter)"]
    class DonationModule["donation/ (Factory, Decorator, Template Method [FLAGGED])"]
    class PaymentModule["payment/ (Strategy, Adapter, Command, State)"]
    class VolunteerModule["volunteer/ (Command, Iterator [FLAGGED])"]
    class EventModule["event/ (Observer, State)"]
    class BeneficiaryModule["beneficiary/ (Facade)"]

    CommModule --> CoreModule : uses DatabaseConnection & User
    DonationModule --> CoreModule : uses DatabaseConnection & User
    DonationModule --> PaymentModule : online donations require payment
    PaymentModule --> CoreModule : uses DatabaseConnection & TransactionManager
    PaymentModule --> DonationModule : DonationPaymentSettlement settles into donations
    VolunteerModule --> CoreModule : uses DatabaseConnection & User
    EventModule --> CoreModule : uses DatabaseConnection & User
    EventModule --> CommModule : sends attendee alerts
    BeneficiaryModule --> CoreModule : uses DatabaseConnection & User
    BeneficiaryModule --> DonationModule : links donation funds
    BeneficiaryModule --> CommModule : sends aid notifications

```