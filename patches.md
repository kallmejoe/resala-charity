# Final patches — `final_patches` branch

Base: `sherqo/fixes` (commit `5ad1f64`). Scope agreed beforehand: **keep every design pattern**,
remove bugs, dead code and safe simplifications only. `SimplePasswordHasher` stays as-is (demo project,
seeded users; see "Reviewed and left alone" below).

Verification for everything below: `mvn -B verify` (72 tests, all green),
`python3 docs/phase2/check_diagram.py` ("OK: the code matches the class diagram"),
and the full GUI walkthrough (`com.resala.gui.GuiWalkthrough`, ~190 checks against the real window).

---

## A. Bugs fixed

### A1. A second modal (or closing the window mid-modal) froze the whole UI — `ModalOverlay`
`ModalOverlay.show()` entered a nested JavaFX event loop. If `show()` was ever called while another
modal was open, the first card was silently evicted, its `closeCallback` never fired, and its nested
event loop never exited — the app hung with no way out. Closing the window while a modal was open had
the same effect (`dismiss` was the only exit path).

Fix (`gui/components/ModalOverlay.java`):
- a static counter of open modals; `show()` refuses to nest ("A modal is already open; modals do not nest.")
- the counter is decremented in `dismiss`
- a `showingProperty` listener on the stage leaves the nested loop when the window hides

### A2. Email-status polling could lie and never stopped — `AdminView`
`showEmailResult` re-read the strategy's single global `lastDeliveryStatus` every 300 ms:
- a `null` status (e.g. the channel switched mid-flight) fell into the final `else` and claimed
  "Sent the message by email." — a false success;
- the `PauseTransition` chain kept running (and toasting) after the user navigated to another page.

Fix (`gui/AdminView.java`): a `usersPage` generation counter, incremented on every render of the
Users page; the polling chain captures the generation at send time and stops if the page was drawn
again. A `null`/unknown status now says "the email status is not known" instead of claiming success.
(Two sends within ~10 s still share one global status field — per-send correlation would need a
change to the `NotificationStrategy` interface, which the class diagram pins; left alone.)

### A3. Profile donations table went stale after leaving the Profile — `ClientPortalView`
`showHome()` never nulled `donationTable`, so after going Home every model-change `refresh()` kept
reading a selection from and re-selecting into a table that was no longer in the scene graph.

Fix: `showHome()` sets `donationTable = null`; the existing null check in `refresh()` does the rest.

### A4. Every successful save in the portal rebuilt the page twice — `ClientPortalView`
The facade already notifies `MainWindow` (observer) → `portal.refresh()`, but the save lambdas in
`becomeVolunteerForm`, `volunteerForEventForm` and `editVolunteerForm` called `refresh()` a second
time — while the form modal was still open. `AdminView` already relied on the observer alone.

Fix: the three redundant `refresh()` calls removed.

### A5. Toast stages leaked when the fade-out did not finish — `Toast`
Removal from the open list happened only in `fadeOut.setOnFinished`. If the owner stage closed or the
node detached before the 2.8 s delay, the stage stayed in `open` forever and later toasts were
positioned above a stale entry.

Fix (`gui/components/Toast.java`): removal moved to `toastStage.setOnHidden` (covers both paths);
the fade-out handler just closes the stage. Also removed a dead `owner != null` re-check.

### A6. Validation stacked tooltips and focus listeners on every failed submit — `FormDialog`
`showValidationError` called `Tooltip.install` and added a new `focusedProperty` listener per failed
submit — repeated bad saves leaked listeners and stacked tooltips.

Fix: the tooltip is installed once per control (kept as the control's user data), its text is updated
on later failures, and the focus listener is added once.

### A7. The fallback dialog threw away everything typed on a failed save — `FormDialog`
The in-app modal keeps the form open when `save` returns an error, but the `Alert`-based fallback
closed the dialog and returned `Optional.empty()` — all input lost, and the two paths behaved
differently.

Fix: the fallback re-opens the same dialog (same controls, values intact) after showing the error,
mirroring the in-app behaviour. (This path only runs when the owner window has no in-app overlay.)

### A8. Card-digit grouping yanked the caret to the end on every keystroke — `PaymentWindow`
`groupCardDigits` always did `positionCaret(grouped.length())`, so backspacing or pasting mid-number
jumped the caret to the end.

Fix: the caret is mapped through the grouping — count digits before the old caret, place the new
caret after that many digits in the grouped text.

### A9. `showLookups` could crash and "singularized" by chopping the last character — `AdminView`
- `tables.entrySet()...orElseThrow()` crashed if the `lookupTable` field ever fell out of sync with
  the map;
- `shown.substring(0, shown.length() - 1)` derived "event type" from "Event types" by deleting the
  trailing 's' — silently wrong for any plural not ending in 's'.

Fix: one `LOOKUP_TABLES` list of records (`label`, `table`, `singular`); the current table is found
with a graceful default instead of `orElseThrow`, and the singular word is stored, not derived.

---

## B. Dead code removed (verified zero callers in main + test, and absent from the class diagram)

| What | Where |
|---|---|
| `Ui.card(...)` — comment said "kept until the redesign"; the redesign happened | `gui/Ui.java` |
| `Ui.themeToggleButton`, `Ui.syncThemeButton` — everything uses the icon variants | `gui/Ui.java` |
| `Ui.icon(String)` single-arg overload — every call site passes a size | `gui/Ui.java` |
| `Ui.ICON_CHECK`, `Ui.ICON_PLUS` | `gui/Ui.java` |
| `Toast.Type.WARNING` | `gui/components/Toast.java` |
| `StatCard.valueLabel(...)` | `gui/components/StatCard.java` |
| `MainWindow.getCurrentUser()` | `gui/MainWindow.java` |
| `Shell(User, Runnable)` 2-arg constructor | `gui/Shell.java` |
| `ClientPortalView(...)` 3-arg constructor | `gui/ClientPortalView.java` |
| `AdminView(...)` 3-arg constructor | `gui/AdminView.java` |

Also fixed an orphaned/misplaced javadoc comment in `Ui` (one documented `pickAll`, one belonged to
`pick`), and dropped the now-unused `Insets` import.

---

## C. Simplifications (safe wins)

### C1. Undo scope comes from the command, not from guessing its text — `command`, `facade`, `gui`
`AdminView.undoMatchesScope` decided whether to show the undo arrow by substring-scanning the
human-readable undo text ("contains `assign`", "`give `", "`aid`"...) — it broke the moment a message
was reworded.

- `Command` gained `default String scope()` (the page the undo belongs to, or null);
  `AssignVolunteerCommand` → `"VOLUNTEERS"`, `RecordDistributionCommand` → `"BENEFICIARIES"`.
- `CommandManager.nextUndoScope()`, `ResalaFacade.nextUndoScope()`, controller action `nextUndoScope`.
- `AdminView.setPageHeaderActions` compares the page scope directly; `undoMatchesScope` deleted.

### C2. `CommandManager` no longer uses the legacy `Stack`
`java.util.Stack` (synchronized, legacy) → `ArrayDeque` with the same semantics. The class diagram
shows the field only by name and visibility, so `check_diagram.py` still passes.

### C3. Event statuses are named constants, not magic strings
`Event.PLANNED / OPEN / ONGOING / COMPLETED` added; the four state objects, `EventService`,
`VolunteerService` and `ResalaFacade.volunteerForEvent` use them instead of `"COMPLETED"`-style
literals. (SQL string literals and pure display code keep their literals.)

### C4. Money totals sum in piastres — `DonationService`
`yearlyStatement` and `totalRaised` accumulated `double` amounts; they now sum `Money.toMinor(...)`
(the same minor-unit representation the database stores) and convert once at the end — no rounding
drift, consistent with `save()`.

### C5. Duplicated UI blocks extracted / reused — `ClientPortalView`
- the inbox-row list is built by `buildInboxListBox(inbox, onRowClick)` in both the home page and
  the profile inbox modal (the `insideModal` boolean flag and the duplicated loop are gone);
- the "Get certificate" button (primary/ghost + disabled + tooltip) was written twice verbatim;
  now `certificateButton(hours, action)`.

### C6. Pattern jargon removed from user-facing strings
- `LifecycleStepper`: title "Lifecycle (State pattern)" → "Event lifecycle"; captions no longer say
  "CompletedState refuses every further step" / "refused by the state object" / "is in PlannedState";
- `PaymentWindow`: the fee line no longer shows `CardPaymentMethod.fee` (Java class name).

The one `GuiWalkthrough` check that asserted the old caption ("the lifecycle box shows PlannedState")
was updated to the new wording ("the lifecycle box shows the event's state", asserts "is planned");
its intent — the box names the event's state — is unchanged.

The receipt window's decorator-layer names are **kept**: `GuiWalkthrough` asserts them and the window
exists to show the Decorator pattern live.

---

## D. Reviewed and left alone (with reasons)

- **`SimplePasswordHasher` (plaintext passwords)** — agreed to keep: demo project, seeded users,
  README already flags it. Upgrading to PBKDF2 would require migrating seed data and test fixtures.
- **`Shell.rowKey` reflection** — a review finding claimed rows without `getId()`/`id()` fall back to
  `toString()` and lose selection after edits (e.g. "Add hours"). Verified **not a bug**: every table
  row type (`Donation`, `Donor`, `Payment`, `Event`, `EventRegistration`, `Volunteer`,
  `VolunteerAssignment`, `Beneficiary`, `Distribution`, `User`, `AuditLog`, lookup records) exposes
  `getId()` or `id()` — records included — so the fallback never fires. Left as a safety net.
- **`Ui.list()` returning an empty list on failure** — also reviewed: `ask()` shows the error as a
  toast before the empty list is returned, so failures are not silent; the placeholder text is just
  optimistic. Left as-is.
- **`Ui.showErrorsInForm` / `formError` global state** — with A1's no-nesting rule in place, the
  window for misattributed errors is closed; the flag is set and cleared inside `Ui.form`'s
  synchronous save. Left as-is.
- **`AppController` dispatch arms `currentUser` / `myHours` / `impactSummary` / `canUndo`** — no view
  calls them, but their `ResalaFacade` methods are part of the model API drawn in the class diagram
  (`myHours` is checked by `check_diagram.py`) and are used by tests / `ImpactReport`. Removing the
  arms while keeping the methods would be inconsistent; kept.
- **`VolunteerService.listVolunteers` N+1 queries** — correct and fine at this data size; a query
  rewrite is not a "safe win". Left as-is.
- **Duplicated modal-card boilerplate (~150 lines across four anonymous `ModalCard`s)** — the agreed
  scope was safe wins only; a shared card builder is a structural rewrite. Left as-is.
- **`DataTable.StatusAwareCell` paints any cell whose text is "PAID"/"OPEN"/...** — accepted
  behaviour for a teaching app; noted, not changed.

---

## E. Verification

| Check | Result |
|---|---|
| `mvn -B verify` | 72 tests, 0 failures |
| `python3 docs/phase2/check_diagram.py` | `OK: the code matches the class diagram.` |
| `GuiWalkthrough` (real window, ~190 checks) | `DONE: 0 failure(s)` |

Docs-in-sync: `README.md` updated (this file is referenced from it); no class was added or removed,
so `diagrams/merged/class-diagram.mermaid` and `docs/phase2/class-diagram-v2.drawio` are untouched.