# Plan (saved for later): make the non-UI code student-level
- **Scope:**
  - UI files are **not touched**: views, `MainWindow`, `Ui`, `Shell`, `gui/components`.
  - The diagram classes are in scope, including `AppController`, `Controller` and `ModelObserver`.
  - `EmailStrategy` stays but is **flagged**.
- **Rules:**
  - Records become plain classes, keeping the same accessor names the UI calls.
  - Switch arrows and `yield` become classic `switch`.
  - Streams and method references become `for` loops.
  - `Optional` becomes `null` plus `if`.
  - Pattern-matching `instanceof` becomes a cast; text blocks become concatenation.
  - No generic helpers, functional interfaces, default methods, `Atomic*` or `synchronized`.
- **Changes:**
  - `Db`: replace the `Row<T>` mapper with a `prepare()` helper plus plain loops in each service.
  - `DonationService`: `creatorFor()` with `if/else`.
  - `EventService`: drop the `Transition` interface.
  - `RealAdminService`: `tableName()` with `if/else`.
  - `ByNeedPolicy` / `FifoPolicy`: simple loops.
  - `FakePaymentProvider`: plain `long` counter instead of `AtomicLong`.
  - `Command.describe()`: no longer a `default` method.
  - `AuthService`: no `Optional`; drop the `PasswordHasher` layer and the `AuthError` codes. Keep `AuthException`.
  - `SessionManager`: no `synchronized`.
  - Facade and `AppController`: classic `switch` and simple helpers.
- **Flagged, not changed:**
  - `EmailStrategy`: real HTTP, timeouts, statuses
  - `ConfigManager`: a second singleton that isn't drawn
- **Verify:** `check_diagram.py` OK, tests green, no `gui/` diff except `AppController`.

_Status: not started. Agreed on 2026-12-18; do it after the Iterator removal._
