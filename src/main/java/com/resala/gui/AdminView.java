package com.resala.gui;

import com.resala.admin.AuditLog;
import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.Distribution;
import com.resala.beneficiary.DistributionPolicy;
import com.resala.donation.Donation;
import com.resala.donation.DonationStatus;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.gui.components.DataTable;
import com.resala.gui.components.FormDialog.Type;
import com.resala.gui.components.Toolbar;
import com.resala.payment.Payment;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import static com.resala.gui.Ui.col;
import static com.resala.gui.Ui.field;

/**
 * The ADMIN pages: dashboard, donations, payments, events, volunteers, beneficiaries, users, lookups, audit log.
 *
 * Every page follows the same rules, so the app feels like one system:
 * - the page's main "new" button is the one dark button, top right;
 * - row actions sit above their table and show only for a row they can work on;
 * - a form's button says what it does ("Record check", "Create event", "Save changes");
 * - a success message starts with what was done: "Added donor Nile Foods.".
 */
public class AdminView {

    private final Ui ui;
    private final Shell shell;
    private Runnable current;
    private TableView<Donation> donationTable;

    public AdminView(Ui ui, User user, Runnable onLogout, BooleanSupplier isDarkTheme, Runnable onToggleTheme) {
        this.ui = ui;
        this.shell = new Shell(user, onLogout, isDarkTheme, onToggleTheme);
        shell.addNav("Dashboard", this::showDashboard);
        shell.addNav("Donations", this::manageDonations);
        shell.addNav("Payments", this::managePayments);
        shell.addNav("Events", this::manageEvents);
        shell.addNav("Volunteers", this::manageVolunteers);
        shell.addNav("Beneficiaries", this::manageBeneficiaries);
        shell.addNav("Users & messages", this::showUsers);
        shell.addNav("Lookup tables", this::showLookups);
        shell.addNav("Audit log", this::showAuditLog);
        showDashboard();
    }

    public Region getRoot() {
        return shell.getRoot();
    }

    public void syncTheme() {
        shell.syncTheme();
    }

    /** After a change: draw the current page again, keeping the selected rows and the scroll position. */
    public void refresh() {
        if (current != null) {
            shell.redraw(current);
        }
    }

    public void undoLastAction() {
        String undone = ui.ask("undo");
        if (undone != null) {
            ui.ok("Undone: " + undone + ".");
        }
    }

    private void setPageHeaderActions(String undoScope, Node... actions) {
        List<Node> list = new ArrayList<>();
        if (undoScope != null) {
            String next = ui.ask("nextUndo");
            // the command itself says which page its undo belongs to; no guessing from its text
            if (next != null && undoScope.equals(ui.ask("nextUndoScope"))) {
                Button undoBtn = new Button();
                undoBtn.getStyleClass().add("btn-icon-quiet");
                undoBtn.setGraphic(Ui.icon(Ui.ICON_UNDO, 16));
                undoBtn.setTooltip(new Tooltip("Undo: " + next));
                undoBtn.setOnAction(e -> undoLastAction());
                list.add(undoBtn);
            }
        }
        if (actions != null) {
            for (Node a : actions) {
                if (a != null) {
                    list.add(a);
                }
            }
        }
        shell.setHeaderActions(list.toArray(Node[]::new));
    }

    /** Added to the success message of an action the undo arrow can take back. */
    private static final String UNDO_HINT = " The arrow at the top undoes it.";

    void selectFirstDonation() {
        if (donationTable != null && !donationTable.getItems().isEmpty()) {
            donationTable.getSelectionModel().select(0);
        }
    }

    // ---------------------------------------------------------------- dashboard and reports

    public void showDashboard() {
        current = this::showDashboard;
        Double raised = ui.ask("totalRaised");

        HBox reportTiles = new HBox(12,
            Ui.actionTile(Ui.ICON_DONATE, "Donation report", "Totals, methods & donor breakdown", () -> report("DONATIONS")),
            Ui.actionTile(Ui.ICON_VOLUNTEERS, "Volunteer report", "Active roster, events & logged hours", () -> report("VOLUNTEERS")),
            Ui.actionTile(Ui.ICON_RECEIPT, "Impact report", "Distributions & beneficiary ratings", () -> report("IMPACT")));

        shell.show("Dashboard", "Dashboard", "Resala at a glance",
            Ui.stats("Money raised", Ui.money(raised == null ? 0 : raised),
                "Donors", String.valueOf(ui.list("listDonors").size()),
                "Events", String.valueOf(ui.list("listEvents").size()),
                "Volunteers", String.valueOf(ui.list("listVolunteers").size()),
                "Beneficiaries", String.valueOf(ui.list("listBeneficiaries").size())),
            Ui.section("Reports", reportTiles));
    }

    private void report(String type) {
        String text = ui.ask("report", "type", type);
        if (text != null) {
            String title = "Impact report";
            if (type.equals("DONATIONS")) {
                title = "Donation report";
            } else if (type.equals("VOLUNTEERS")) {
                title = "Volunteer report";
            }
            ui.preview(title, text);
        }
    }

    // ---------------------------------------------------------------- donations

    public void manageDonations() {
        current = this::manageDonations;
        List<Donor> donors = new ArrayList<>(ui.<Donor>list("listDonors"));
        donors.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));   // A to Z, "ahmed" next to "Ahmed"
        List<Event> events = ui.list("listEvents");
        Map<Long, String> names = donors.stream().collect(Collectors.toMap(Donor::getId, Donor::getName));
        TableView<Donor> donorTable = Ui.table(donors, "No donors yet. Use \"Add donor\" to create one.",
            col("Name", 200, Donor::getName),
            col("Email", 220, d -> nz(d.getEmail())),
            col("Phone", 140, d -> nz(d.getPhone())));
        donationTable = Ui.table(newestFirst(ui.list("allDonations")), "No donations yet. Use \"Record check\" or \"Record goods\".",
            col("Date", 100, d -> d.getDate().toString()),
            col("Donor", 130, d -> names.getOrDefault(d.getDonorId(), "")),
            col("Donation", 240, Ui::describe),
            col("Campaign", 120, d -> campaignName(events, d.getCampaignEventId())),
            col("Status", 100, d -> d.getStatus().name()));

        HBox donorSelectionActions = Toolbar.whenSelected(donorTable,
            Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(donorTable).ifPresentOrElse(this::donorForm, this::selectFirst)),
            Toolbar.ghost("Yearly statement", e -> selected(donorTable).ifPresentOrElse(d -> {
                String text = ui.ask("yearlyStatement", "donorId", d.getId(), "year", LocalDate.now().getYear());
                if (text != null) {
                    ui.preview("Yearly statement · " + d.getName(), text);
                }
            }, this::selectFirst)),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(donorTable).ifPresentOrElse(d -> {
                if (ui.confirmDanger("Delete donor", "Delete " + d.getName() + "? This cannot be undone.", "Delete")
                        && ui.run("deleteDonor", "id", d.getId())) {
                    ui.ok("Deleted donor " + d.getName() + ".");
                }
            }, this::selectFirst)));
        HBox donorHeaderActions = Toolbar.of(donorSelectionActions, Toolbar.ghost("Add donor", e -> donorForm(null)));

        HBox donationHeaderActions = Toolbar.whenSelected(donationTable,
            Toolbar.onlyWhen(donationTable, d -> d.getStatus() == DonationStatus.PAID,
                Toolbar.ghost("Receipt", e -> selected(donationTable).ifPresentOrElse(this::receiptForm, this::selectFirst))),
            Toolbar.onlyWhen(donationTable, d -> d.getStatus() == DonationStatus.PENDING,
                Toolbar.danger("Cancel donation", e -> selected(donationTable).ifPresentOrElse(d -> {
                    if (ui.confirmDanger("Cancel donation", "Cancel " + Ui.describe(d) + "? It can no longer be paid.", "Cancel donation")
                            && ui.run("cancelDonation", "donationId", d.getId())) {
                        ui.ok("Cancelled the donation.");
                    }
                }, this::selectFirst))));

        shell.show("Donations", "Donations", "Donors, donations received at the branch, and receipts",
            Ui.sectionWithActions("Donors", donorHeaderActions, donorTable),
            Ui.sectionWithActions("Donations", donationHeaderActions, donationTable));
        // Online donations are made and paid by the donors themselves; staff record what arrives in hand.
        // No undo arrow here: a check or goods count as received (paid) at once, and a paid donation is never removed.
        setPageHeaderActions(null,
            Toolbar.ghost("Record goods", e -> recordGoods(donors, events)),
            Toolbar.primary("Record check", e -> recordCheck(donors, events)));
    }

    /** Donations with the newest at the top (the list from the model is oldest first). */
    static List<Donation> newestFirst(List<Donation> donations) {
        List<Donation> sorted = new ArrayList<>(donations);
        sorted.sort((a, b) -> a.getDate().equals(b.getDate())
            ? Long.compare(b.getId(), a.getId())
            : b.getDate().compareTo(a.getDate()));
        return sorted;
    }

    /** The campaign a donation was given for, or "" when none. */
    private static String campaignName(List<Event> events, long eventId) {
        for (Event e : events) {
            if (e.getId() == eventId) {
                return e.getTitle();
            }
        }
        return "";
    }

    // ---------------------------------------------------------------- payments

    public void managePayments() {
        current = this::managePayments;
        List<Payment> payments = ui.list("paymentHistory");
        double totalPaid = payments.stream().filter(Payment::isPaid).mapToDouble(Payment::getAmount).sum();
        double totalFees = payments.stream().filter(Payment::isPaid).mapToDouble(Payment::getFee).sum();

        Map<Long, String> donorOfDonation = new HashMap<>();
        Map<Long, String> donorNames = new HashMap<>();
        for (Donor d : ui.<Donor>list("listDonors")) {
            donorNames.put(d.getId(), d.getName());
        }
        for (Donation d : ui.<Donation>list("allDonations")) {
            donorOfDonation.put(d.getId(), donorNames.getOrDefault(d.getDonorId(), ""));
        }
        TableView<Payment> paymentTable = Ui.readOnlyTable(payments, "No online payments yet",
            // the two #id columns are narrow so the date and the money fit at the smallest window size
            col("#", 50, p -> "#" + p.getId()),
            col("Donation", 88, p -> "#" + p.getDonationId()),
            col("Donor", 110, p -> donorOfDonation.getOrDefault(p.getDonationId(), "")),
            col("Date", 105, p -> p.getDate() == null ? "" : p.getDate().toString()),
            col("Amount", 115, p -> Ui.money(p.getAmount())),
            col("Fee", 95, p -> Ui.money(p.getFee())),
            col("Method", 75, p -> DataTable.niceWord(p.getMethodName())),
            col("Status", 80, p -> p.getStatus().name()));

        shell.show("Payments", "Payments", "Online payments made by donors, with the gateway fee",
            Ui.stats("Paid online", Ui.money(totalPaid),
                "Gateway fees", Ui.money(totalFees),
                "Payments", String.valueOf(payments.size())),
            paymentTable);
    }

    private void donorForm(Donor existing) {
        ui.form(existing == null ? "Add donor" : "Edit donor", existing == null ? "Add donor" : "Save changes", f -> {
            boolean ok = existing == null
                ? ui.ask("addDonor", "name", f.get("name"), "email", f.get("email"), "phone", f.get("phone")) != null
                : ui.run("updateDonor", "id", existing.getId(), "name", f.get("name"), "email", f.get("email"), "phone", f.get("phone"));
            if (ok) {
                ui.ok((existing == null ? "Added donor " : "Updated donor ") + f.get("name") + ".");
            }
            return ok;
        },
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("email", "Email", Type.TEXT, false, existing == null ? "" : nz(existing.getEmail())),
            field("phone", "Phone", Type.TEXT, false, existing == null ? "" : nz(existing.getPhone())));
    }

    /** A check that arrived at the branch: counted as received (paid) at once. */
    private void recordCheck(List<Donor> donors, List<Event> events) {
        if (donors.isEmpty()) {
            ui.info("Add the donor first (Donors, \"Add donor\").");
            return;
        }
        Map<String, Donor> donorChoices = Ui.choices(donors, Donor::getName);
        Map<String, Event> campaignChoices = Ui.choices(Ui.campaigns(events), Ui::eventLabel);
        ui.form("Record a check", "Record check", f -> {
            Donor donor = donorChoices.get(String.valueOf(f.get("donor")));
            Donation d = ui.ask("donate", "type", "CHECK", "donorId", donor.getId(), "amount", f.get("amount"),
                "checkNumber", f.get("checkNumber"), "bankName", f.get("bankName"),
                "campaignEventId", campaignId(campaignChoices, f.get("campaign")));
            if (d != null) {
                ui.ok("Recorded a check of " + Ui.money(d.getAmount()) + " from " + donor.getName() + ".");
            }
            return d != null;
        },
            field("donor", "Donor", Type.COMBO, true, List.copyOf(donorChoices.keySet())),
            field("amount", "Amount (EGP)", Type.NUMBER, true),
            field("checkNumber", "Check number", Type.TEXT, true),
            field("bankName", "Bank", Type.TEXT, false),
            field("campaign", "Campaign", Type.COMBO, false, List.copyOf(campaignChoices.keySet())));
    }

    /** Goods (food boxes, clothes...) that arrived at the branch, with their estimated value. */
    private void recordGoods(List<Donor> donors, List<Event> events) {
        if (donors.isEmpty()) {
            ui.info("Add the donor first (Donors, \"Add donor\").");
            return;
        }
        Map<String, Donor> donorChoices = Ui.choices(donors, Donor::getName);
        Map<String, Event> campaignChoices = Ui.choices(Ui.campaigns(events), Ui::eventLabel);
        ui.form("Record goods", "Record goods", f -> {
            Donor donor = donorChoices.get(String.valueOf(f.get("donor")));
            Donation d = ui.ask("donate", "type", "IN_KIND", "donorId", donor.getId(), "amount", f.get("amount"),
                "item", f.get("item"), "quantity", f.get("quantity"),
                "campaignEventId", campaignId(campaignChoices, f.get("campaign")));
            if (d != null) {
                ui.ok("Recorded " + Ui.describe(d) + " from " + donor.getName() + ".");
            }
            return d != null;
        },
            field("donor", "Donor", Type.COMBO, true, List.copyOf(donorChoices.keySet())),
            field("item", "Items", Type.TEXT, true),
            field("quantity", "Quantity", Type.WHOLE, true, "1", 1),
            field("amount", "Estimated value (EGP)", Type.NUMBER, true),
            field("campaign", "Campaign", Type.COMBO, false, List.copyOf(campaignChoices.keySet())));
    }

    /** The id of the campaign picked in a form, or 0 for none. */
    static long campaignId(Map<String, Event> choices, Object picked) {
        Event e = picked == null ? null : choices.get(picked.toString());
        return e == null ? 0 : e.getId();
    }

    /** Live receipt: tick the tax section or thank-you note and see the Decorator layers change. */
    private void receiptForm(Donation d) {
        ReceiptBuilder.open(ui, d, false, false);
    }

    // ---------------------------------------------------------------- events

    public void manageEvents() {
        current = this::manageEvents;
        List<Event> events = ui.list("listEvents");
        TableView<Event> eventTable = Ui.table(events, "No events yet. Use \"New event\" to plan one.",
            col("Event", 200, Event::getTitle),
            col("Date", 100, e -> e.getDate().toString()),
            col("Where", 130, e -> nz(e.getLocation())),
            col("Type", 110, e -> e.getType() == null ? "" : e.getType().name()),
            col("Capacity", 75, e -> String.valueOf(e.getCapacity())),
            col("State", 115, Event::getStatus));
        Map<Long, String> names = usernames();
        TableView<EventRegistration> regTable = Ui.table(List.of(), "Select an event above to see who registered",
            col("Ticket", 150, EventRegistration::ticketCode),
            col("User", 120, r -> names.getOrDefault(r.userId(), "")),
            col("Attended", 90, r -> Ui.yesNo(r.attended())));

        // Who is working at the selected event (VolunteerService.assignmentsFor).
        Map<Long, String> volunteerNames = new HashMap<>();
        for (Volunteer v : ui.<Volunteer>list("listVolunteers")) {
            volunteerNames.put(v.getId(), v.getName());
        }
        TableView<VolunteerAssignment> crewTable = Ui.readOnlyTable(List.of(), "Select an event above to see its volunteers",
            col("Volunteer", 180, a -> volunteerNames.getOrDefault(a.volunteerId(), "")),
            col("Task", 200, VolunteerAssignment::task),
            col("Hours", 80, a -> String.valueOf(a.hours())));

        HBox eventActions = Toolbar.whenSelected(eventTable,
            // Each lifecycle button shows only in the state where it is the next step (State pattern on screen).
            Toolbar.onlyWhen(eventTable, ev -> !ev.getStatus().equals("COMPLETED"),
                Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(eventTable).ifPresentOrElse(this::eventForm, this::selectFirst))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("PLANNED"),
                Toolbar.ghost("Open registration", e -> eventAction(eventTable, "openEvent", "Opened registration for "))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("OPEN"),
                Toolbar.ghost("Start event", e -> selected(eventTable).ifPresent(ev -> {
                    if (ui.confirm("Start event", "Start " + ev.getTitle() + "? Registration closes and this cannot be undone.", "Start event")) {
                        eventAction(eventTable, "startEvent", "Started ");
                    }
                }))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("ONGOING"),
                Toolbar.ghost("Complete event", e -> selected(eventTable).ifPresent(ev -> {
                    if (ui.confirm("Complete event", "Mark " + ev.getTitle() + " as completed? It cannot be edited afterwards.", "Complete event")) {
                        eventAction(eventTable, "completeEvent", "Completed ");
                    }
                }))),
            // a reminder only makes sense while people are registered and the event is not over
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("OPEN") || ev.getStatus().equals("ONGOING"),
                Toolbar.ghost("Send reminder", e -> eventAction(eventTable, "sendReminder", "Sent a reminder to the attendees of "))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("PLANNED") || ev.getStatus().equals("OPEN"),
                Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(eventTable).ifPresentOrElse(ev -> {
                    if (ui.confirmDanger("Delete event", "Delete " + ev.getTitle() + "? Registered people will be told.", "Delete")) {
                        eventAction(eventTable, "deleteEvent", "Deleted ");
                    }
                }, this::selectFirst))));

        HBox regActions = Toolbar.whenSelected(regTable,
            Toolbar.onlyWhen(regTable, r -> !r.attended() && eventHasStarted(eventTable),
                Toolbar.ghost("Mark attended", e -> selected(regTable).ifPresentOrElse(r -> {
                    if (ui.run("markAttended", "registrationId", r.id())) {
                        ui.ok("Marked " + names.getOrDefault(r.userId(), "the attendee") + " as attended.");
                    }
                }, this::selectFirst))));

        LifecycleStepper lifecycle = new LifecycleStepper();
        VBox regSection = Ui.sectionWithActions("Registrations", regActions, regTable);
        VBox crewSection = Ui.section("Volunteers", crewTable);
        eventTable.getSelectionModel().selectedItemProperty().addListener((o, a, ev) -> {
            lifecycle.show(ev);
            regTable.getItems().setAll(ev == null ? List.of() : ui.<EventRegistration>list("registrationsFor", "eventId", ev.getId()));
            crewTable.getItems().setAll(ev == null ? List.of() : ui.<VolunteerAssignment>list("assignmentsFor", "eventId", ev.getId()));
            regTable.setPlaceholder(emptyHint(ev == null ? "Select an event above to see who registered" : "Nobody has registered yet"));
            crewTable.setPlaceholder(emptyHint(ev == null ? "Select an event above to see its volunteers" : "No volunteers assigned yet"));
            // the detail sections name the event they show
            Ui.setSectionTitle(regSection, ev == null ? "Registrations" : "Registrations · " + ev.getTitle());
            Ui.setSectionTitle(crewSection, ev == null ? "Volunteers" : "Volunteers · " + ev.getTitle());
        });

        shell.show("Events", "Events", "Plan events, move them through their life, and see who comes",
            Ui.sectionWithActions("Schedule", eventActions, eventTable),
            lifecycle,
            regSection,
            crewSection);
        setPageHeaderActions(null, Toolbar.primary("New event", e -> eventForm(null)));
    }

    private static Label emptyHint(String text) {
        Label empty = new Label(text);
        empty.getStyleClass().add("empty-hint");
        return empty;
    }

    /** Attendance can be marked once the selected event has started. */
    private static boolean eventHasStarted(TableView<Event> eventTable) {
        Event event = eventTable.getSelectionModel().getSelectedItem();
        return event != null && hasStarted(event);
    }

    private static boolean hasStarted(Event event) {
        return event.getStatus().equals("ONGOING") || event.getStatus().equals("COMPLETED");
    }

    /** Runs an event action on the selected event; the message is followed by the event's title. */
    private void eventAction(TableView<Event> table, String action, String done) {
        selected(table).ifPresentOrElse(e -> {
            if (ui.run(action, "id", e.getId())) {
                ui.ok(done + e.getTitle() + ".");
            }
        }, this::selectFirst);
    }

    private void eventForm(Event existing) {
        List<EventType> types = ui.list("eventTypes");
        String currentType = (existing != null && existing.getType() != null) ? existing.getType().toString() : null;
        ui.form(existing == null ? "New event" : "Edit event", existing == null ? "Create event" : "Save changes", f -> {
            EventType type = Ui.pick(types, f.get("type"));
            Object[] values = {"title", f.get("title"), "date", f.get("date"), "location", f.get("location"),
                "capacity", f.get("capacity"), "type", type, "id", existing == null ? 0 : existing.getId()};
            boolean ok = existing == null ? ui.ask("createEvent", values) != null : ui.run("updateEvent", values);
            if (ok) {
                ui.ok(existing == null ? "Created event " + f.get("title") + "."
                    : "Updated event " + f.get("title") + ". Registered people were told.");
            }
            return ok;
        },
            field("title", "Title", Type.TEXT, true, existing == null ? "" : existing.getTitle()),
            field("date", "Date", Type.DATE, true, existing == null ? LocalDate.now().plusDays(7) : existing.getDate()),
            field("location", "Location", Type.TEXT, false, existing == null ? "" : nz(existing.getLocation())),
            field("capacity", "Capacity", Type.WHOLE, true, existing == null ? "50" : String.valueOf(existing.getCapacity()), 1),
            field("type", "Event type", Type.COMBO, false, types.stream().map(EventType::toString).toList(), currentType));
    }

    // ---------------------------------------------------------------- volunteers

    public void manageVolunteers() {
        current = this::manageVolunteers;
        List<Volunteer> volunteers = ui.list("listVolunteers");
        List<Event> events = ui.list("listEvents");
        Map<Long, Event> eventById = new HashMap<>();
        for (Event e : events) {
            eventById.put(e.getId(), e);
        }
        TableView<Volunteer> volTable = Ui.table(volunteers, "No volunteers yet. Use \"Add volunteer\" to add one.",
            col("Name", 165, Volunteer::getName),
            col("Phone", 135, v -> nz(v.getPhone())),
            col("Skills", 170, v -> v.getSkills().stream().map(Skill::name).collect(Collectors.joining(", "))),
            col("Preferred types", 135, v -> v.getPreferredTypes().stream().map(EventType::name).collect(Collectors.joining(", "))),
            col("Available", 90, v -> Ui.yesNo(v.isAvailable())),
            col("Hours", 75, v -> String.valueOf(v.getTotalHours())));
        TableView<VolunteerAssignment> assignTable = Ui.table(List.of(), "Select a volunteer above to see their events",
            col("Event", 220, a -> eventById.containsKey(a.eventId()) ? Ui.eventLabel(eventById.get(a.eventId())) : ""),
            col("State", 100, a -> eventById.containsKey(a.eventId()) ? eventById.get(a.eventId()).getStatus() : ""),
            col("Task", 170, VolunteerAssignment::task),
            col("Hours", 70, a -> String.valueOf(a.hours())));

        HBox volActions = Toolbar.whenSelected(volTable,
            Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(volTable).ifPresentOrElse(this::volunteerForm, this::selectFirst)),
            Toolbar.ghost("Assign to event", e -> selected(volTable).ifPresentOrElse(v -> assignForm(v, events), this::selectFirst)),
            Toolbar.onlyWhen(volTable, v -> v.getTotalHours() >= Certificate.REQUIRED_HOURS,
                Toolbar.ghost("Certificate", e -> selected(volTable).ifPresentOrElse(v -> {
                    Certificate c = ui.ask("certificate", "volunteerId", v.getId());
                    if (c != null) {
                        ui.preview("Certificate · " + v.getName(), Ui.certificateText(c, v.getName()));
                    }
                }, this::selectFirst))),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(volTable).ifPresentOrElse(v -> {
                if (ui.confirmDanger("Delete volunteer", "Delete " + v.getName() + "? This cannot be undone.", "Delete")
                        && ui.run("deleteVolunteer", "id", v.getId())) {
                    ui.ok("Deleted volunteer " + v.getName() + ".");
                }
            }, this::selectFirst)));

        // Hours can only be added once the event has started (the service refuses it before).
        HBox assignActions = Toolbar.whenSelected(assignTable,
            Toolbar.onlyWhen(assignTable, a -> eventById.containsKey(a.eventId()) && hasStarted(eventById.get(a.eventId())),
                Toolbar.ghost("Add hours", e -> selected(assignTable).ifPresentOrElse(this::hoursForm, this::selectFirst))));

        VBox assignSection = Ui.sectionWithActions("Events", assignActions, assignTable);
        volTable.getSelectionModel().selectedItemProperty().addListener((o, a, v) -> {
            assignTable.getItems().setAll(v == null ? List.of() : ui.<VolunteerAssignment>list("assignmentsOf", "volunteerId", v.getId()));
            assignTable.setPlaceholder(emptyHint(v == null ? "Select a volunteer above to see their events" : "Not assigned to any event yet"));
            Ui.setSectionTitle(assignSection, v == null ? "Events" : "Events · " + v.getName());
        });

        shell.show("Volunteers", "Volunteers",
            "Assign volunteers to events, add their hours, and issue certificates at " + Certificate.REQUIRED_HOURS + " hours",
            Ui.sectionWithActions("All volunteers", volActions, volTable),
            assignSection);
        setPageHeaderActions("VOLUNTEERS", Toolbar.primary("Add volunteer", e -> volunteerForm(null)));
    }

    private void hoursForm(VolunteerAssignment a) {
        ui.form("Add hours", "Add hours", f -> {
            boolean ok = ui.run("logHours", "assignmentId", a.id(), "hours", f.get("hours"));
            if (ok) {
                ui.ok("Added " + f.get("hours") + " hour(s) for " + a.task() + ".");
            }
            return ok;
        }, field("hours", "Hours to add (" + a.hours() + " logged so far)", Type.WHOLE, true, "1", 1));
    }

    private void volunteerForm(Volunteer existing) {
        List<Skill> skills = ui.list("skills");
        List<EventType> types = ui.list("eventTypes");
        List<Skill> hasSkills = existing == null ? List.of() : existing.getSkills();
        List<EventType> likes = existing == null ? List.of() : existing.getPreferredTypes();
        ui.form(existing == null ? "Add volunteer" : "Edit volunteer", existing == null ? "Add volunteer" : "Save changes", f -> {
            Object[] values = {"id", existing == null ? 0 : existing.getId(), "name", f.get("name"), "phone", f.get("phone"),
                "available", f.get("available"),
                "skills", Ui.pickAll(skills, f.get("skills")),
                "preferences", Ui.pickAll(types, f.get("preferences"))};
            boolean ok = existing == null ? ui.ask("addVolunteer", values) != null : ui.run("updateVolunteer", values);
            if (ok) {
                ui.ok((existing == null ? "Added volunteer " : "Updated volunteer ") + f.get("name") + ".");
            }
            return ok;
        },
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("phone", "Phone", Type.TEXT, false, existing == null ? "" : nz(existing.getPhone())),
            field("skills", "Skills", Type.CHOICES, true, Ui.names(skills), Ui.names(hasSkills)),
            field("preferences", "Preferred event types (none = any)", Type.CHOICES, false, Ui.names(types), Ui.names(likes)),
            field("available", "Available", Type.CHECKBOX, false, "Available for events", existing == null ? Boolean.TRUE : Boolean.valueOf(existing.isAvailable())));
    }

    private void assignForm(Volunteer v, List<Event> events) {
        Map<String, Event> eventChoices = Ui.choices(Ui.campaigns(events), Ui::eventLabel);
        if (eventChoices.isEmpty()) {
            ui.info("There is no event to assign to. Create an event first.");
            return;
        }
        ui.form("Assign " + v.getName() + " to an event", "Assign", f -> {
            Event e = eventChoices.get(String.valueOf(f.get("event")));
            boolean ok = ui.ask("assignVolunteer", "volunteerId", v.getId(), "eventId", e.getId(), "task", taskOrDefault(f.get("task"))) != null;
            if (ok) {
                ui.ok("Assigned " + v.getName() + " to " + e.getTitle() + "." + UNDO_HINT);
            }
            return ok;
        },
            field("event", "Event", Type.COMBO, true, List.copyOf(eventChoices.keySet())),
            field("task", "Task (optional)", Type.TEXT, false));
    }

    /** An empty task means "General help", the same on the admin and the user side. */
    static String taskOrDefault(Object task) {
        return task == null || task.toString().isBlank() ? "General help" : task.toString().trim();
    }

    // ---------------------------------------------------------------- beneficiaries

    public void manageBeneficiaries() {
        current = this::manageBeneficiaries;
        List<Beneficiary> people = ui.list("listBeneficiaries");
        TableView<Beneficiary> table = Ui.table(people, "No beneficiaries yet. Use \"Add beneficiary\" to register a family.",
            col("Name", 190, Beneficiary::getName),
            col("Family", 80, b -> String.valueOf(b.getFamilySize())),
            col("Need", 120, b -> b.getNeedType() == null ? "" : b.getNeedType().name()),
            col("Need level", 100, b -> b.getNeedLevel() + "/5"),
            col("Since", 120, b -> b.getRegisteredOn().toString()));
        TableView<Distribution> history = Ui.readOnlyTable(List.of(), "Select a beneficiary above to see the aid they received",
            col("Date", 120, d -> d.date().toString()),
            col("Aid", 160, Distribution::item),
            col("Quantity", 85, d -> String.valueOf(d.quantity())));

        HBox selectionActions = Toolbar.whenSelected(table,
            Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(table).ifPresentOrElse(this::beneficiaryForm, this::selectFirst)),
            Toolbar.ghost("Give aid", e -> selected(table).ifPresentOrElse(this::giveAidForm, this::selectFirst)),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(table).ifPresentOrElse(b -> {
                if (ui.confirmDanger("Delete beneficiary", "Delete " + b.getName() + "? This cannot be undone.", "Delete")
                        && ui.run("deleteBeneficiary", "id", b.getId())) {
                    ui.ok("Deleted beneficiary " + b.getName() + ".");
                }
            }, this::selectFirst)));
        // Distribute works on everyone who needs the item, so it is always there (not tied to a row).
        HBox registryActions = Toolbar.of(selectionActions, Toolbar.ghost("Distribute aid", e -> distributeForm()));

        VBox historySection = Ui.section("Aid history", history);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            history.getItems().setAll(b == null ? List.of() : ui.<Distribution>list("aidHistory", "beneficiaryId", b.getId()));
            history.setPlaceholder(emptyHint(b == null ? "Select a beneficiary above to see the aid they received" : "No aid received yet"));
            Ui.setSectionTitle(historySection, b == null ? "Aid history" : "Aid history · " + b.getName());
        });

        shell.show("Beneficiaries", "Beneficiaries", "Families we help and the aid they received",
            Ui.sectionWithActions("All beneficiaries", registryActions, table),
            historySection);
        setPageHeaderActions("BENEFICIARIES",
            Toolbar.ghost("Impact report", e -> report("IMPACT")),
            Toolbar.ghost("Add impact note", e -> impactForm()),
            Toolbar.primary("Add beneficiary", e -> beneficiaryForm(null)));
    }

    private void beneficiaryForm(Beneficiary existing) {
        List<NeedType> needs = ui.list("needTypes");
        String currentNeed = (existing != null && existing.getNeedType() != null) ? existing.getNeedType().toString() : null;
        ui.form(existing == null ? "Add beneficiary" : "Edit beneficiary", existing == null ? "Add beneficiary" : "Save changes", f -> {
            Object[] values = {"id", existing == null ? 0 : existing.getId(), "name", f.get("name"), "familySize", f.get("familySize"),
                "needType", Ui.pick(needs, f.get("needType")), "needLevel", f.get("needLevel")};
            boolean ok = existing == null ? ui.ask("addBeneficiary", values) != null : ui.run("updateBeneficiary", values);
            if (ok) {
                ui.ok((existing == null ? "Added beneficiary " : "Updated beneficiary ") + f.get("name") + ".");
            }
            return ok;
        },
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("familySize", "Family size", Type.WHOLE, true, existing == null ? "1" : String.valueOf(existing.getFamilySize()), 1),
            field("needType", "Need", Type.COMBO, true, needs.stream().map(NeedType::toString).toList(), currentNeed),
            field("needLevel", "Need level (1 low – 5 urgent)", Type.WHOLE, true, existing == null ? "3" : String.valueOf(existing.getNeedLevel()), 1, 5));
    }

    private void giveAidForm(Beneficiary b) {
        List<NeedType> needs = ui.list("needTypes");
        String usual = b.getNeedType() == null ? null : b.getNeedType().toString();
        ui.form("Give aid to " + b.getName(), "Give aid", f -> {
            boolean ok = ui.ask("giveAid", "beneficiaryId", b.getId(), "item", f.get("item"), "quantity", f.get("quantity")) != null;
            if (ok) {
                ui.ok("Gave " + f.get("quantity") + " " + f.get("item") + " to " + b.getName() + "." + UNDO_HINT);
            }
            return ok;
        },
            field("item", "Aid type", Type.COMBO, true, needs.stream().map(NeedType::toString).toList(), usual),
            field("quantity", "Quantity", Type.WHOLE, true, "1", 1));
    }

    /** Shares the units among everyone who needs them; the policy (Strategy) is picked in the same form. */
    private void distributeForm() {
        List<NeedType> needs = ui.list("needTypes");
        List<DistributionPolicy> policies = ui.list("policies");
        String currentPolicy = ui.ask("policyName");
        ui.form("Distribute aid", "Distribute", f -> {
            if (!ui.run("setPolicy", "policy", f.get("policy"))) {
                return false;
            }
            List<Distribution> given = ui.ask("distribute", "item", f.get("item"), "quantity", f.get("quantity"));
            if (given != null) {
                ui.ok("Distributed " + f.get("quantity") + " " + f.get("item") + " to " + given.size()
                    + " famil" + (given.size() == 1 ? "y" : "ies") + " (" + f.get("policy") + " policy).");
            }
            return given != null;
        },
            field("item", "Aid type", Type.COMBO, true, needs.stream().map(NeedType::toString).toList()),
            field("quantity", "Units available", Type.WHOLE, true, "1", 1),
            field("policy", "How to share them (families get aid once every 30 days)", Type.COMBO, true,
                policies.stream().map(DistributionPolicy::getName).toList(), currentPolicy));
    }

    private void impactForm() {
        ui.form("Add impact note", "Save note", f -> {
            boolean ok = ui.ask("addImpactNote", "program", f.get("program"), "note", f.get("note"), "rating", f.get("rating")) != null;
            if (ok) {
                ui.ok("Saved an impact note for " + f.get("program") + ".");
            }
            return ok;
        },
            field("program", "Program", Type.TEXT, true),
            field("note", "What changed for the families?", Type.TEXTAREA, true),
            field("rating", "Rating (1 low – 5 high)", Type.WHOLE, true, "4", 1, 5));
    }

    // ---------------------------------------------------------------- users, messages and channel

    public void showUsers() {
        current = this::showUsers;
        usersPage++;
        List<User> users = ui.list("users");
        TableView<User> table = Ui.table(users, "No accounts yet",
            col("Username", 160, User::getUsername),
            col("Email", 230, User::getEmail),
            col("Role", 85, u -> DataTable.niceWord(u.getRole().name())),
            col("Active", 75, u -> Ui.yesNo(u.isActive())));

        ComboBox<String> channel = new ComboBox<>();
        Ui.attachDarkPopupSync(channel);
        channel.getItems().setAll("EMAIL", "SMS", "SOCIAL");
        channel.setMinWidth(110);   // never squeeze it so small that the chosen channel is hidden
        String currentChannel = ui.ask("channel");
        channel.setValue(currentChannel);

        Boolean emailConfigured = ui.ask("emailConfigured");
        boolean resendReady = Boolean.TRUE.equals(emailConfigured);
        Label resendStatus = Ui.statusPill(
            resendReady
                ? "Resend is connected: emails are sent and also kept in the inbox."
                : "No Resend key: messages only go to the in-app inbox.",
            resendReady);
        boolean isEmail = "EMAIL".equalsIgnoreCase(currentChannel);
        resendStatus.setVisible(isEmail);
        resendStatus.setManaged(isEmail);

        channel.setOnAction(e -> {
            String selectedChannel = channel.getValue();
            if (ui.run("setChannel", "channel", selectedChannel)) {
                boolean emailMode = "EMAIL".equalsIgnoreCase(selectedChannel);
                resendStatus.setVisible(emailMode);
                resendStatus.setManaged(emailMode);
                ui.ok("Messages now go out by " + selectedChannel + ".");
            }
        });

        Button sendMsgBtn = Toolbar.ghost("Send message", e -> selected(table).ifPresentOrElse(u -> ui.form("Message to " + u.getUsername(), "Send", f -> {
            boolean ok = ui.run("sendMessage", "userId", u.getId(), "text", f.get("text"));
            if (ok) {
                if ("EMAIL".equalsIgnoreCase(channel.getValue())) {
                    showEmailResult(EMAIL_STATUS_CHECKS, usersPage);
                } else {
                    ui.ok("Sent the message to " + u.getUsername() + " by " + channel.getValue() + ".");
                }
            }
            return ok;
        }, field("text", "Message", Type.TEXTAREA, true)), this::selectFirst));
        sendMsgBtn.setGraphic(Ui.icon(Ui.ICON_SEND, 14));
        sendMsgBtn.setGraphicTextGap(7);

        HBox userActions = Toolbar.whenSelected(table,
            // one clear button for the change that is possible, instead of "Make admin / user"
            Toolbar.onlyWhen(table, u -> u.getRole() == Role.USER,
                Toolbar.ghost("Make admin", e -> selected(table).ifPresent(u -> changeRole(u, "ADMIN")))),
            Toolbar.onlyWhen(table, u -> u.getRole() == Role.ADMIN,
                Toolbar.ghost("Make user", e -> selected(table).ifPresent(u -> changeRole(u, "USER")))),
            Toolbar.onlyWhen(table, User::isActive,
                Toolbar.ghost("Disable", e -> selected(table).ifPresent(u -> {
                    if (ui.confirmDanger("Disable account", u.getUsername() + " will not be able to log in until enabled again.", "Disable")
                            && ui.run("manageUser", "user", u, "active", false)) {
                        ui.ok("Disabled " + u.getUsername() + ".");
                    }
                }))),
            Toolbar.onlyWhen(table, u -> !u.isActive(),
                Toolbar.ghost("Enable", e -> selected(table).ifPresent(u -> {
                    if (ui.run("manageUser", "user", u, "active", true)) {
                        ui.ok("Enabled " + u.getUsername() + ".");
                    }
                }))),
            sendMsgBtn);

        HBox channelControls = new HBox(10, resendStatus, channel);
        channelControls.setAlignment(Pos.CENTER_RIGHT);

        shell.show("Users & messages", "Users & messages", "Accounts, roles, and how messages are sent",
            Ui.sectionWithActions("Accounts", userActions, table),
            Ui.inlinePanel("Messaging channel",
                "How notifications and messages are sent",
                channelControls));
    }

    private void changeRole(User u, String role) {
        String question = role.equals("ADMIN")
            ? "Make " + u.getUsername() + " an admin? They will see and change everything on these pages."
            : "Make " + u.getUsername() + " a normal user? They lose access to the admin pages.";
        String action = role.equals("ADMIN") ? "Make admin" : "Make user";
        if (ui.confirm("Change role", question, action) && ui.run("manageUser", "user", u, "role", role)) {
            ui.ok(u.getUsername() + " is now " + (role.equals("ADMIN") ? "an admin." : "a user."));
        }
    }

    /** How many times (every 300 ms) to look at the email status while it is still being sent: about 10 seconds. */
    private static final int EMAIL_STATUS_CHECKS = 34;

    /** Counts page renders, so a polling chain stops when the user has left this page. */
    private int usersPage;

    /**
     * The email is sent on a background thread, so its status is "SENDING" at first.
     * Look again every 300 ms until it is known, then show the matching message.
     * The chain stops as soon as this page is drawn again (the user moved on).
     */
    private void showEmailResult(int checksLeft, int pageAtSend) {
        if (pageAtSend != usersPage) {
            return;   // the user is somewhere else now; this result belongs to the past
        }
        String status = ui.ask("lastEmailStatus");
        if ("SENDING".equals(status) && checksLeft > 0) {
            PauseTransition wait = new PauseTransition(Duration.millis(300));
            wait.setOnFinished(e -> showEmailResult(checksLeft - 1, pageAtSend));
            wait.play();
            return;
        }
        if ("SENT".equals(status)) {
            ui.ok("Sent the email (Resend) and saved it to the inbox.");
        } else if ("SKIPPED_NO_API_KEY".equals(status)) {
            ui.ok("Saved the message to the in-app inbox (no Resend API key, so no email was sent).");
        } else if ("SKIPPED_LOCAL_ADDRESS".equals(status)) {
            ui.ok("Saved the message to the in-app inbox (a local address, so no email was sent).");
        } else if (status != null && status.startsWith("FAILED:")) {
            ui.info("Saved the message to the inbox, but the email failed (" + status + ").");
        } else if ("SENDING".equals(status)) {
            ui.info("Saved the message to the inbox. The email is still being sent.");
        } else {
            ui.info("Saved the message to the inbox; the email status is not known.");
        }
    }

    // ---------------------------------------------------------------- lookup tables

    private String lookupTable = "event_types";

    /** One lookup table the way the screen shows it: the combo label, the database table, and the singular word for buttons and messages. */
    private record LookupTable(String label, String table, String singular) {}

    private static final List<LookupTable> LOOKUP_TABLES = List.of(
        new LookupTable("Event types", "event_types", "event type"),
        new LookupTable("Skills", "skills", "skill"),
        new LookupTable("Need types", "need_types", "need type"));

    public void showLookups() {
        current = this::showLookups;
        ComboBox<String> tableChoice = new ComboBox<>();
        Ui.attachDarkPopupSync(tableChoice);
        tableChoice.getItems().setAll(LOOKUP_TABLES.stream().map(LookupTable::label).toList());
        LookupTable shown = LOOKUP_TABLES.stream()
            .filter(t -> t.table().equals(lookupTable))
            .findFirst()
            .orElse(LOOKUP_TABLES.get(0));
        lookupTable = shown.table();
        tableChoice.setValue(shown.label());
        tableChoice.setOnAction(e -> {
            lookupTable = LOOKUP_TABLES.stream()
                .filter(t -> t.label().equals(tableChoice.getValue()))
                .findFirst()
                .orElse(shown)
                .table();
            showLookups();
        });
        String one = shown.singular();
        List<Object> rows = ui.list("lookups", "table", lookupTable);
        TableView<Object> table = Ui.table(rows, "No " + shown.label().toLowerCase(Locale.ROOT) + " yet. Use \"Add\" to create one.",
            col("Name", 340, Object::toString));

        HBox lookupSelectionActions = Toolbar.whenSelected(table,
            Toolbar.ghost("Rename", e -> selected(table).ifPresentOrElse(r -> ui.form("Rename " + one, "Rename", f -> {
                boolean ok = ui.run("updateLookup", "table", lookupTable, "id", lookupId(r), "name", f.get("name"));
                if (ok) {
                    ui.ok("Renamed " + one + " " + r + " to " + f.get("name") + ".");
                }
                return ok;
            }, field("name", "New name", Type.TEXT, true, r.toString())), this::selectFirst)),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(table).ifPresentOrElse(r -> {
                if (ui.confirmDanger("Delete " + one, "Delete " + one + " " + r + "?", "Delete")
                        && ui.run("deleteLookup", "table", lookupTable, "id", lookupId(r))) {
                    ui.ok("Deleted " + one + " " + r + ".");
                }
            }, this::selectFirst)));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox filterBar = new HBox(12, tableChoice, spacer, lookupSelectionActions);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setMinHeight(34);

        shell.show("Lookup tables", "Lookup tables", "Event types, volunteer skills, and beneficiary needs",
            new VBox(10, filterBar, table));
        setPageHeaderActions(null, Toolbar.primary("Add " + one, e -> ui.form("Add " + one, "Add", f -> {
            boolean ok = ui.run("addLookup", "table", lookupTable, "name", f.get("name"));
            if (ok) {
                ui.ok("Added " + one + " " + f.get("name") + ".");
            }
            return ok;
        }, field("name", "Name", Type.TEXT, true))));
    }

    private static long lookupId(Object row) {
        if (row instanceof EventType t) return t.id();
        if (row instanceof Skill s) return s.id();
        if (row instanceof NeedType n) return n.id();
        throw new IllegalArgumentException("Not a lookup row: " + row);
    }

    // ---------------------------------------------------------------- audit log

    public void showAuditLog() {
        current = this::showAuditLog;
        Map<Long, String> names = usernames();
        TableView<AuditLog> auditTable = Ui.readOnlyTable(ui.<AuditLog>list("auditLog"), "No activity recorded yet",
            col("When", 145, a -> Ui.localTime(a.time())),
            col("Who", 90, a -> a.userId() == 0 ? "System" : names.getOrDefault(a.userId(), "")),
            col("What happened", 440, a -> readableAudit(a.action())));
        shell.show("Audit log", "Audit log", "Everything that happened, newest first", auditTable);
    }

    /** The audit log names lookup tables as in the database ("event_types"); show them in words. */
    static String readableAudit(String action) {
        return action.replace("event_types", "event types").replace("need_types", "need types");
    }

    // ---------------------------------------------------------------- helpers

    /** User id -> username, to show names instead of "#5". */
    private Map<Long, String> usernames() {
        Map<Long, String> names = new HashMap<>();
        for (User u : ui.<User>list("users")) {
            names.put(u.getId(), u.getUsername());
        }
        return names;
    }

    private static <T> java.util.Optional<T> selected(TableView<T> table) {
        return java.util.Optional.ofNullable(table.getSelectionModel().getSelectedItem());
    }

    private void selectFirst() {
        ui.info("Select a row first.");
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
