# Student-level simplification (short version)

_Status: **done** on 2026-12-18._

Goal: the code the Dr will read (the pattern classes and the MVC controller) should be plain course-level Java.
The behaviour, the class diagram and the set of classes all stay the same. No UI file is touched.

## What changed

| File | Pattern | Before | After |
|---|---|---|---|
| `event/EventService` | Observer + State | private `Transition` interface + `Event::open` method references | `openEvent` / `startEvent` / `completeEvent` each call `event.open()` (etc.), then `saveStatusAndNotify(...)` |
| `event/Event` | State | arrow `switch` | classic `switch` with `return` |
| `beneficiary/ByNeedPolicy` | Strategy | streams, `double[]` remainder trick, `Comparator...reversed()`, `merge`, `removeIf` | 3 plain loops: whole shares, leftover items by biggest fraction, drop zeros |
| `beneficiary/FifoPolicy` | Strategy | `stream().sorted(Comparator...thenComparing)` | copy the list, sort by date then id, same `for` loop |
| `gui/AppController` | MVC controller | arrow `switch` with 23 `yield`s, generic `list(in, key, Class<T>)` helper, pattern `instanceof` | classic `switch` (`case "login": return ...;`), plain `skills(in)` / `eventTypes(in)` helpers, normal casts |
| `facade/ResalaFacade` | Facade | arrow switches, `orElseThrow(() -> ...)`, stream filter | `if/else`, `null` checks, a `for` loop |
| `payment/PaymentService.methodNamed` | Strategy | arrow `switch` | classic `switch` |
| `payment/FakePaymentProvider` | Adapter (adaptee) | `AtomicLong` | plain `long` counter |
| `auth/SessionManager` | (used by the Proxy) | `synchronized` on every method | plain methods |

## Left as it is, on purpose

- `core/Db` and the `rs -> new X(...)` row mappers in the services: plumbing, not a pattern. If asked:
  "this lambda turns one database row into an object".
- Java `record`s (EventType, Skill, Message, ...): normal Java 17, turning them into classes is only boilerplate.
- `PasswordHasher` / `AuthError`: not in the diagram, and `AuthError` is used by `MainWindow` (UI).
- **Flagged:** `EmailStrategy` (real HTTP, timeouts, statuses) and `ConfigManager` (a second singleton that isn't drawn).

## How it was checked

- `mvn test`: 46/46 pass.
- `python3 docs/phase2/check_diagram.py`: `OK: the code matches the class diagram.` (84 classes, 97 relationships)
- `ByNeedPolicy` / `FifoPolicy`: old and new versions gave the same result (amounts and order) on 200,000 random inputs.
- `GuiSnapshots`: every screen renders and works as before.
