# View

The only layer allowed to print or read input.

## Shape

- One interface per screen: `DonationView`, `VolunteerView`, `EventView`,
  `BeneficiaryView`, `CommunicationView`, `ControlPanelView`.
- One console implementation per screen (`ConsoleDonationView`, ...).
- `ConsoleMenu` is a dispatcher: login, filter menu items by `Session.can(...)`,
  hand control to a view. Keep it under ~150 lines.
- `UiFactory` / `ConsoleUiFactory` pick the implementation family. A future
  JavaFX family (`FxUiFactory`) must not require changes in controllers.
- JavaFX GUI views live in `gui/views/` (e.g. `UserDashboardView`,
  `AdminDashboardView`, `DonationView`, `EventView`, ...). They extend
  `BaseView` and own their own layout + CSS; they never hold business rules.

## JavaFX dashboard (`gui/views/UserDashboardView.java`)

The user-facing dashboard presents three pillar cards — Volunteering, Donation,
and Account/Profile — each a clickable card that navigates to its screen.

- **Theme toggle:** a sun/moon icon button (`ICON_SUN` / `ICON_MOON`) toggles
  the `dark-theme` style class on the root pane. The button shows a tooltip
  ("Switch to Light Theme" / "Switch to Dark Theme") and is styled with the
  `.icon-btn` class (36×36, no padding, rounded corners).
- **Pillar cards:** each card (`pillar-card`) shows a large 96×96 vector icon
  inside a `pillar-icon-wrap` (164×164, rounded), a centered action label
  (`pillar-action`), and no title/description text. Cards are 320–380 px tall
  and stretch to fill their grid cell.
- **Profile avatar:** the account header avatar uses `profile-avatar-wrap`
  (50×50, rounded) with the `ICON_PROFILE` icon.
- **Dark theme:** when the `dark-theme` style class is active, `pillar-icon-wrap`
  and `profile-avatar-wrap` switch their background to `#2A2A2A`.

## CSS classes (`src/main/resources/styles.css`)

| Class | Purpose |
|-------|---------|
| `.icon-btn` | Square icon button: 36×36, centered, no padding, 8px radius |
| `.profile-avatar-wrap` | 50×50 rounded avatar container, 12px radius |
| `.pillar-card` | White card with border, centered content |
| `.pillar-icon-wrap` | Rounded icon container (64px light / 164px dashboard) |
| `.pillar-title` | Card title text |
| `.pillar-desc` | Card description text |
| `.pillar-action` | Card action label |
| `.pillar-icon` | Vector icon stroke |
| `dark-theme` | Applied to root pane; inverts wrap backgrounds |

## Rules

- No business rules, no SQL, no direct service-to-service calls.
- Views return plain data (forms/DTOs) to controllers, never entities half-filled.
