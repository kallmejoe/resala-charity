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

/** The ADMIN pages: dashboard, donations, payments, events, volunteers, beneficiaries, users, lookups, audit log. */
public class AdminView {

    private final Ui ui;
    private final Shell shell;
    private Runnable current;
    private TableView<Donation> donationTable;

    public AdminView(Ui ui, User user, Runnable onLogout) {
        this(ui, user, onLogout, () -> false, () -> {});
    }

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
            ui.ok("Undone: " + undone);
        }
    }

    private void setPageHeaderActions(String undoScope, Node... actions) {
        List<Node> list = new ArrayList<>();
        if (undoScope != null) {
            String next = ui.ask("nextUndo");
            if (next != null && undoMatchesScope(undoScope, next)) {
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

    private static boolean undoMatchesScope(String scope, String next) {
        String lower = next.toLowerCase(Locale.ROOT);
        return switch (scope) {
            case "DONATIONS" -> lower.contains("donation") || lower.contains("record ");
            case "VOLUNTEERS" -> lower.contains("assign") || lower.contains("volunteer");
            case "BENEFICIARIES" -> lower.contains("give ") || lower.contains("beneficiar")
                || lower.contains("aid") || lower.contains("distribut");
            default -> false;
        };
    }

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
            Ui.stats("Raised", Ui.money(raised == null ? 0 : raised),
                "Donors", String.valueOf(ui.list("listDonors").size()),
                "Events", String.valueOf(ui.list("listEvents").size()),
                "Volunteers", String.valueOf(ui.list("listVolunteers").size()),
                "Beneficiaries", String.valueOf(ui.list("listBeneficiaries").size())),
            Ui.section("Reports", reportTiles));
    }

    private void report(String type) {
        String text = ui.ask("report", "type", type);
        if (text != null) {
            ui.preview("Report", text);
        }
    }

    // ---------------------------------------------------------------- donations

    public void manageDonations() {
        current = this::manageDonations;
        List<Donor> donors = ui.list("listDonors");
        Map<Long, String> names = donors.stream().collect(Collectors.toMap(Donor::getId, Donor::getName));
        TableView<Donor> donorTable = Ui.table(donors,
            col("Name", 200, Donor::getName),
            col("Email", 220, d -> nz(d.getEmail())),
            col("Phone", 140, d -> nz(d.getPhone())));
        donationTable = Ui.table(ui.list("allDonations"),
            col("Date", 120, d -> d.getDate().toString()),
            col("Donor", 170, d -> names.getOrDefault(d.getDonorId(), "#" + d.getDonorId())),
            col("Donation", 380, Donation::describe),
            col("Status", 110, d -> d.getStatus().name()));

        HBox donorSelectionActions = Toolbar.whenSelected(donorTable,
            Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(donorTable).ifPresentOrElse(this::donorForm, this::selectFirst)),
            Toolbar.ghost("Yearly statement", e -> selected(donorTable).ifPresentOrElse(d -> {
                String text = ui.ask("yearlyStatement", "donorId", d.getId(), "year", LocalDate.now().getYear());
                if (text != null) {
                    ui.preview("Yearly statement", text);
                }
            }, this::selectFirst)),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(donorTable).ifPresentOrElse(d -> {
                if (ui.confirm("Delete donor", "Delete " + d.getName() + "?") && ui.run("deleteDonor", "id", d.getId())) {
                    ui.ok("Donor deleted.");
                }
            }, this::selectFirst)));
        HBox donorHeaderActions = Toolbar.of(donorSelectionActions, Toolbar.ghost("Add donor", e -> donorForm(null)));

        HBox donationHeaderActions = Toolbar.whenSelected(donationTable,
            Toolbar.onlyWhen(donationTable, d -> d.getStatus() == DonationStatus.PAID,
                Toolbar.ghost("Receipt", e -> selected(donationTable).ifPresentOrElse(this::receiptForm, this::selectFirst))),
            Toolbar.onlyWhen(donationTable, d -> d.getStatus() == DonationStatus.PENDING,
                Toolbar.danger("Cancel pending", e -> selected(donationTable).ifPresentOrElse(d -> {
                    if (ui.confirm("Cancel donation", "Cancel " + d.describe() + "? It can no longer be paid.")
                            && ui.run("cancelDonation", "donationId", d.getId())) {
                        ui.ok("Donation cancelled.");
                    }
                }, this::selectFirst))));

        shell.show("Donations", "Donations", "Manage donors, record donations, and issue tax receipts",
            Ui.sectionWithActions("Donors", donorHeaderActions, donorTable),
            Ui.sectionWithActions("Donations", donationHeaderActions, donationTable));
        setPageHeaderActions("DONATIONS", Toolbar.primary("Record donation", e -> recordDonation(donors)));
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
        TableView<Payment> paymentTable = Ui.readOnlyTable(payments, "No payment transactions yet",
            // the two #id columns are narrow so the date and the money fit at the smallest window size
            col("#", 50, p -> "#" + p.getId()),
            col("Donation", 88, p -> "#" + p.getDonationId()),
            col("Donor", 110, p -> donorOfDonation.getOrDefault(p.getDonationId(), "")),
            col("Date", 105, p -> p.getDate() == null ? "" : p.getDate().toString()),
            col("Amount", 115, p -> Ui.money(p.getAmount())),
            col("Fee", 95, p -> Ui.money(p.getFee())),
            col("Method", 75, p -> DataTable.niceWord(p.getMethodName())),
            col("Status", 80, p -> p.getStatus().name()));

        shell.show("Payments", "Payments", "Payment transactions, gateway fees, and settlement status",
            Ui.stats("Total Paid", Ui.money(totalPaid),
                "Processing Fees", Ui.money(totalFees),
                "Transactions", String.valueOf(payments.size())),
            paymentTable);
    }

    private void donorForm(Donor existing) {
        ui.form(existing == null ? "Add donor" : "Edit donor", f -> {
            boolean ok = existing == null
                ? ui.ask("addDonor", "name", f.get("name"), "email", f.get("email"), "phone", f.get("phone")) != null
                : ui.run("updateDonor", "id", existing.getId(), "name", f.get("name"), "email", f.get("email"), "phone", f.get("phone"));
            if (ok) {
                ui.ok("Donor saved.");
            }
            return ok;
        },
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("email", "Email", Type.TEXT, false, existing == null ? "" : nz(existing.getEmail())),
            field("phone", "Phone", Type.TEXT, false, existing == null ? "" : nz(existing.getPhone())));
    }

    private void recordDonation(List<Donor> donors) {
        if (donors.isEmpty()) {
            ui.info("Add a donor first.");
            return;
        }
        ui.form("Record donation (can be undone)", f -> {
            Donor donor = Ui.pick(donors, f.get("donor"));
            Donation d = ui.ask("donate", "type", f.get("type"), "donorId", donor.getId(), "amount", f.get("amount"),
                "checkNumber", f.get("checkNumber"), "bankName", f.get("bankName"), "item", f.get("item"), "quantity", f.get("quantity"));
            if (d != null) {
                ui.ok("Recorded: " + d.describe());
            }
            return d != null;
        },
            field("donor", "Donor", Type.COMBO, true, donors.stream().map(Donor::toString).toList()),
            field("type", "Type", Type.COMBO, true, List.of("CHECK", "IN_KIND", "ONLINE")),
            field("amount", "Amount / estimated value (EGP)", Type.NUMBER, true),
            field("checkNumber", "Check number (checks)", Type.TEXT, false),
            field("bankName", "Bank (checks)", Type.TEXT, false),
            field("item", "Items (in-kind)", Type.TEXT, false),
            field("quantity", "Quantity (in-kind)", Type.WHOLE, false, null, 1));
    }

    /** Live receipt: tick the tax section or thank-you note and see the Decorator layers change. */
    private void receiptForm(Donation d) {
        ReceiptBuilder.open(ui, d, false, false);
    }

    // ---------------------------------------------------------------- events

    public void manageEvents() {
        current = this::manageEvents;
        List<Event> events = ui.list("listEvents");
        TableView<Event> eventTable = Ui.table(events,
            col("Event", 220, Event::getTitle),
            col("Date", 120, e -> e.getDate().toString()),
            col("Where", 140, e -> nz(e.getLocation())),
            col("Type", 115, e -> e.getType() == null ? "" : e.getType().name()),
            col("Capacity", 90, e -> String.valueOf(e.getCapacity())),
            col("State", 115, Event::getStatus));
        Map<Long, String> names = usernames();
        TableView<EventRegistration> regTable = Ui.table(List.of(), "Select an event above to view its registrations",
            col("Ticket", 150, EventRegistration::ticketCode),
            col("User", 120, r -> names.getOrDefault(r.userId(), "#" + r.userId())),
            col("Attended", 90, r -> Ui.yesNo(r.attended())));
        eventTable.getSelectionModel().selectedItemProperty().addListener((o, a, e) -> {
            regTable.getItems().setAll(e == null ? List.of() : ui.<EventRegistration>list("registrationsFor", "eventId", e.getId()));
            Label empty = new Label(e == null ? "Select an event above to view its registrations" : "Nobody has registered for this event yet");
            empty.getStyleClass().add("empty-hint");
            regTable.setPlaceholder(empty);
        });

        // Who is working at the selected event (VolunteerService.assignmentsFor).
        Map<Long, String> volunteerNames = new HashMap<>();
        for (Volunteer v : ui.<Volunteer>list("listVolunteers")) {
            volunteerNames.put(v.getId(), v.getName());
        }
        TableView<VolunteerAssignment> crewTable = Ui.readOnlyTable(List.of(), "Select an event above to see its volunteers",
            col("Volunteer", 180, a -> volunteerNames.getOrDefault(a.volunteerId(), "#" + a.volunteerId())),
            col("Task", 200, VolunteerAssignment::task),
            col("Hours", 80, a -> String.valueOf(a.hours())));
        eventTable.getSelectionModel().selectedItemProperty().addListener((o, a, e) -> {
            crewTable.getItems().setAll(e == null ? List.of() : ui.<VolunteerAssignment>list("assignmentsFor", "eventId", e.getId()));
            Label empty = new Label(e == null ? "Select an event above to see its volunteers" : "No volunteers assigned yet");
            empty.getStyleClass().add("empty-hint");
            crewTable.setPlaceholder(empty);
        });

        HBox eventActions = Toolbar.whenSelected(eventTable,
            // Each lifecycle button shows only in the state where it is the next step (State pattern on screen).
            Toolbar.onlyWhen(eventTable, ev -> !ev.getStatus().equals("COMPLETED"),
                Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(eventTable).ifPresentOrElse(this::eventForm, this::selectFirst))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("PLANNED"),
                Toolbar.ghost("Open", e -> eventAction(eventTable, "openEvent", "Registration is open."))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("OPEN"),
                Toolbar.ghost("Start", e -> selected(eventTable).ifPresent(ev -> {
                    if (ui.confirm("Start event", "Start " + ev.getTitle() + "? Registration closes and this cannot be undone.")) {
                        eventAction(eventTable, "startEvent", "Event started.");
                    }
                }))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("ONGOING"),
                Toolbar.ghost("Complete", e -> selected(eventTable).ifPresent(ev -> {
                    if (ui.confirm("Complete event", "Mark " + ev.getTitle() + " as completed? It cannot be edited afterwards.")) {
                        eventAction(eventTable, "completeEvent", "Event completed.");
                    }
                }))),
            Toolbar.onlyWhen(eventTable, ev -> !ev.getStatus().equals("COMPLETED"),
                Toolbar.ghost("Send reminder", e -> eventAction(eventTable, "sendReminder", "Reminder sent to attendees."))),
            Toolbar.onlyWhen(eventTable, ev -> ev.getStatus().equals("PLANNED") || ev.getStatus().equals("OPEN"),
                Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(eventTable).ifPresentOrElse(ev -> {
                    if (ui.confirm("Delete event", "Delete " + ev.getTitle() + "? Attendees will be told.")) {
                        eventAction(eventTable, "deleteEvent", "Event deleted.");
                    }
                }, this::selectFirst))));

        HBox regActions = Toolbar.whenSelected(regTable,
            Toolbar.onlyWhen(regTable, r -> !r.attended() && eventHasStarted(eventTable),
                Toolbar.ghost("Mark attended", e -> selected(regTable).ifPresentOrElse(r -> {
                    if (ui.run("markAttended", "registrationId", r.id())) {
                        ui.ok("Attendance saved.");
                    }
                }, this::selectFirst))));

        LifecycleStepper lifecycle = new LifecycleStepper();
        eventTable.getSelectionModel().selectedItemProperty().addListener((o, a, ev) -> lifecycle.show(ev));

        shell.show("Events", "Events", "Plan events, track lifecycle status, and manage attendee registrations",
            Ui.sectionWithActions("Schedule", eventActions, eventTable),
            lifecycle,
            Ui.sectionWithActions("Selected Event Registrations", regActions, regTable),
            Ui.section("Selected Event Volunteers", crewTable));
        setPageHeaderActions(null, Toolbar.primary("New event", e -> eventForm(null)));
    }

    /** Attendance can be marked once the selected event has started. */
    private static boolean eventHasStarted(TableView<Event> eventTable) {
        Event event = eventTable.getSelectionModel().getSelectedItem();
        return event != null && (event.getStatus().equals("ONGOING") || event.getStatus().equals("COMPLETED"));
    }

    private void eventAction(TableView<Event> table, String action, String done) {
        selected(table).ifPresentOrElse(e -> {
            if (ui.run(action, "id", e.getId())) {
                ui.ok(done);
            }
        }, this::selectFirst);
    }

    private void eventForm(Event existing) {
        List<EventType> types = ui.list("eventTypes");
        String currentType = (existing != null && existing.getType() != null) ? existing.getType().toString() : null;
        ui.form(existing == null ? "New event" : "Edit event (attendees will be told)", f -> {
            EventType type = Ui.pick(types, f.get("type"));
            Object[] values = {"title", f.get("title"), "date", f.get("date"), "location", f.get("location"),
                "capacity", f.get("capacity"), "type", type, "id", existing == null ? 0 : existing.getId()};
            boolean ok = existing == null ? ui.ask("createEvent", values) != null : ui.run("updateEvent", values);
            if (ok) {
                ui.ok("Event saved.");
            }
            return ok;
        },
            field("title", "Title", Type.TEXT, true, existing == null ? "" : existing.getTitle()),
            field("date", "Date", Type.DATE, true, existing == null ? LocalDate.now().plusDays(7) : existing.getDate()),
            field("location", "Location", Type.TEXT, false, existing == null ? "" : nz(existing.getLocation())),
            field("capacity", "Capacity", Type.WHOLE, true, existing == null ? "50" : String.valueOf(existing.getCapacity()), 1),
            field("type", "Type", Type.COMBO, false, types.stream().map(EventType::toString).toList(), currentType));
    }

    // ---------------------------------------------------------------- volunteers

    public void manageVolunteers() {
        current = this::manageVolunteers;
        List<Volunteer> volunteers = ui.list("listVolunteers");
        List<Event> events = ui.list("listEvents");
        TableView<Volunteer> volTable = Ui.table(volunteers,
            col("Name", 165, Volunteer::getName),
            col("Phone", 135, v -> nz(v.getPhone())),
            col("Skills", 170, v -> v.getSkills().stream().map(Skill::name).collect(Collectors.joining(", "))),
            col("Prefers", 135, v -> v.getPreferredTypes().stream().map(EventType::name).collect(Collectors.joining(", "))),
            col("Available", 90, v -> Ui.yesNo(v.isAvailable())),
            col("Hours", 75, v -> String.valueOf(v.getTotalHours())));
        TableView<VolunteerAssignment> assignTable = Ui.table(List.of(), "Select a volunteer above to view assignments",
            col("Event", 220, a -> events.stream().filter(e -> e.getId() == a.eventId()).map(Event::toString).findFirst().orElse("#" + a.eventId())),
            col("Task", 170, VolunteerAssignment::task),
            col("Hours", 70, a -> String.valueOf(a.hours())));
        volTable.getSelectionModel().selectedItemProperty().addListener((o, a, v) ->
            assignTable.getItems().setAll(v == null ? List.of() : ui.<VolunteerAssignment>list("assignmentsOf", "volunteerId", v.getId())));

        HBox volActions = Toolbar.whenSelected(volTable,
            Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(volTable).ifPresentOrElse(this::volunteerForm, this::selectFirst)),
            Toolbar.ghost("Assign to event", e -> selected(volTable).ifPresentOrElse(v -> assignForm(v, events), this::selectFirst)),
            Toolbar.onlyWhen(volTable, v -> v.getTotalHours() >= Certificate.REQUIRED_HOURS,
                Toolbar.ghost("Certificate", e -> selected(volTable).ifPresentOrElse(v -> {
                    Certificate c = ui.ask("certificate", "volunteerId", v.getId());
                    if (c != null) {
                        ui.preview("Certificate", c.text());
                    }
                }, this::selectFirst))),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(volTable).ifPresentOrElse(v -> {
                if (ui.confirm("Delete volunteer", "Delete " + v.getName() + "?") && ui.run("deleteVolunteer", "id", v.getId())) {
                    ui.ok("Volunteer deleted.");
                }
            }, this::selectFirst)));

        HBox assignActions = Toolbar.whenSelected(assignTable,
            Toolbar.ghost("Log hours", e -> selected(assignTable).ifPresentOrElse(a -> ui.form("Log hours", f -> {
                boolean ok = ui.run("logHours", "assignmentId", a.id(), "hours", f.get("hours"));
                if (ok) {
                    ui.ok("Hours logged.");
                }
                return ok;
            }, field("hours", "Hours worked", Type.WHOLE, true, null, 1)), this::selectFirst)));

        shell.show("Volunteers", "Volunteers",
            "Assign qualified volunteers, log hours, and issue certificates at " + Certificate.REQUIRED_HOURS + " hours",
            Ui.sectionWithActions("Roster", volActions, volTable),
            Ui.sectionWithActions("Selected Volunteer Assignments", assignActions, assignTable));
        setPageHeaderActions("VOLUNTEERS", Toolbar.primary("Add volunteer", e -> volunteerForm(null)));
    }

    private void volunteerForm(Volunteer existing) {
        List<Skill> skills = ui.list("skills");
        List<EventType> types = ui.list("eventTypes");
        List<Skill> hasSkills = existing == null ? List.of() : existing.getSkills();
        List<EventType> likes = existing == null ? List.of() : existing.getPreferredTypes();
        ui.form(existing == null ? "Add volunteer" : "Edit volunteer", f -> {
            Object[] values = {"id", existing == null ? 0 : existing.getId(), "name", f.get("name"), "phone", f.get("phone"),
                "available", f.get("available"),
                "skills", Ui.pickAll(skills, f.get("skills")),
                "preferences", Ui.pickAll(types, f.get("preferences"))};
            boolean ok = existing == null ? ui.ask("addVolunteer", values) != null : ui.run("updateVolunteer", values);
            if (ok) {
                ui.ok("Volunteer saved.");
            }
            return ok;
        },
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("phone", "Phone", Type.TEXT, false, existing == null ? "" : nz(existing.getPhone())),
            field("skills", "Skills", Type.CHOICES, false, Ui.names(skills), Ui.names(hasSkills)),
            field("preferences", "Preferred kinds of event (none = any)", Type.CHOICES, false, Ui.names(types), Ui.names(likes)),
            field("available", "Available", Type.CHECKBOX, false, "Available for assignments", existing == null ? Boolean.TRUE : Boolean.valueOf(existing.isAvailable())));
    }

    private void assignForm(Volunteer v, List<Event> events) {
        List<Event> active = events.stream().filter(e -> !e.getStatus().equals("COMPLETED")).toList();
        if (active.isEmpty()) {
            ui.info("There is no event to assign to. Create an event first.");
            return;
        }
        ui.form("Assign " + v.getName() + " (can be undone)", f -> {
            Event e = Ui.pick(active, f.get("event"));
            boolean ok = ui.ask("assignVolunteer", "volunteerId", v.getId(), "eventId", e.getId(), "task", f.get("task")) != null;
            if (ok) {
                ui.ok(v.getName() + " assigned to " + e.getTitle() + ".");
            }
            return ok;
        },
            field("event", "Event", Type.COMBO, true, active.stream().map(Event::toString).toList()),
            field("task", "Task", Type.TEXT, false, "General help"));
    }

    // ---------------------------------------------------------------- beneficiaries

    public void manageBeneficiaries() {
        current = this::manageBeneficiaries;
        List<Beneficiary> people = ui.list("listBeneficiaries");
        TableView<Beneficiary> table = Ui.table(people,
            col("Name", 190, Beneficiary::getName),
            col("Family", 80, b -> String.valueOf(b.getFamilySize())),
            col("Needs", 120, b -> b.getNeedType() == null ? "" : b.getNeedType().name()),
            col("Need level", 100, b -> b.getNeedLevel() + "/5"),
            col("Since", 120, b -> b.getRegisteredOn().toString()));
        TableView<Distribution> history = Ui.readOnlyTable(List.of(), "Select a beneficiary above to view aid history",
            col("Date", 120, d -> d.date().toString()),
            col("Aid", 160, Distribution::item),
            col("Quantity", 85, d -> String.valueOf(d.quantity())));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) ->
            history.getItems().setAll(b == null ? List.of() : ui.<Distribution>list("aidHistory", "beneficiaryId", b.getId())));

        List<DistributionPolicy> policies = ui.list("policies");
        ComboBox<String> policyBox = new ComboBox<>();
        Ui.attachDarkPopupSync(policyBox);
        policyBox.getItems().setAll(policies.stream().map(DistributionPolicy::getName).toList());
        policyBox.setValue(ui.ask("policyName"));
        policyBox.setOnAction(e -> {
            if (policyBox.getValue() != null && ui.run("setPolicy", "policy", policyBox.getValue())) {
                ui.ok("Distribution policy: " + policyBox.getValue());
            }
        });

        HBox beneficiaryActions = Toolbar.whenSelected(table,
            Toolbar.icon(Ui.ICON_EDIT, "Edit", e -> selected(table).ifPresentOrElse(this::beneficiaryForm, this::selectFirst)),
            Toolbar.ghost("Give aid", e -> selected(table).ifPresentOrElse(this::giveAidForm, this::selectFirst)),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(table).ifPresentOrElse(b -> {
                if (ui.confirm("Delete beneficiary", "Delete " + b.getName() + "?") && ui.run("deleteBeneficiary", "id", b.getId())) {
                    ui.ok("Beneficiary deleted.");
                }
            }, this::selectFirst)));

        Button distributeBtn = Toolbar.primary("Distribute aid", e -> distributeForm());
        distributeBtn.setMinWidth(Region.USE_PREF_SIZE);
        Button impactNoteBtn = Toolbar.ghost("Add impact note", e -> impactForm());
        impactNoteBtn.setGraphic(Ui.icon(Ui.ICON_PLUS, 14));
        impactNoteBtn.setGraphicTextGap(6);
        Button impactReportBtn = Toolbar.ghost("Impact report", e -> report("IMPACT"));
        impactReportBtn.setGraphic(Ui.icon(Ui.ICON_RECEIPT, 14));
        impactReportBtn.setGraphicTextGap(6);

        shell.show("Beneficiaries", "Beneficiaries", "Who needs what, what they received, and the impact of our programs",
            Ui.sectionWithActions("Registry", beneficiaryActions, table),
            Ui.section("Selected Beneficiary Aid History", history),
            Ui.inlinePanel("Aid Distribution",
                "Allocation policy · max once per 30 days per item",
                policyBox, distributeBtn),
            Ui.inlinePanel("Program Impact",
                "Record beneficiary outcomes and generate impact summaries",
                impactNoteBtn, impactReportBtn));
        setPageHeaderActions("BENEFICIARIES", Toolbar.primary("Add beneficiary", e -> beneficiaryForm(null)));
    }

    private void beneficiaryForm(Beneficiary existing) {
        List<NeedType> needs = ui.list("needTypes");
        String currentNeed = (existing != null && existing.getNeedType() != null) ? existing.getNeedType().toString() : null;
        ui.form(existing == null ? "Add beneficiary" : "Edit beneficiary", f -> {
            Object[] values = {"id", existing == null ? 0 : existing.getId(), "name", f.get("name"), "familySize", f.get("familySize"),
                "needType", Ui.pick(needs, f.get("needType")), "needLevel", f.get("needLevel")};
            boolean ok = existing == null ? ui.ask("addBeneficiary", values) != null : ui.run("updateBeneficiary", values);
            if (ok) {
                ui.ok("Beneficiary saved.");
            }
            return ok;
        },
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("familySize", "Family size", Type.WHOLE, true, existing == null ? "1" : String.valueOf(existing.getFamilySize()), 1),
            field("needType", "Main need", Type.COMBO, true, needs.stream().map(NeedType::toString).toList(), currentNeed),
            field("needLevel", "Need level (1 low - 5 urgent)", Type.WHOLE, true, existing == null ? "3" : String.valueOf(existing.getNeedLevel()), 1, 5));
    }

    private void giveAidForm(Beneficiary b) {
        List<NeedType> needs = ui.list("needTypes");
        ui.form("Give aid to " + b.getName() + " (can be undone)", f -> {
            boolean ok = ui.ask("giveAid", "beneficiaryId", b.getId(), "item", f.get("item"), "quantity", f.get("quantity")) != null;
            if (ok) {
                ui.ok("Aid recorded.");
            }
            return ok;
        },
            field("item", "Kind of aid", Type.COMBO, true, needs.stream().map(NeedType::toString).toList()),
            field("quantity", "Quantity", Type.WHOLE, true, "1", 1));
    }

    private void distributeForm() {
        List<NeedType> needs = ui.list("needTypes");
        ui.form("Distribute", f -> {
            List<Distribution> given = ui.ask("distribute", "item", f.get("item"), "quantity", f.get("quantity"));
            if (given != null) {
                ui.ok("Given to " + given.size() + " beneficiaries.");
            }
            return given != null;
        },
            field("item", "Kind of aid", Type.COMBO, true, needs.stream().map(NeedType::toString).toList()),
            field("quantity", "Total units available", Type.WHOLE, true, null, 1));
    }

    private void impactForm() {
        ui.form("Impact note", f -> {
            boolean ok = ui.ask("addImpactNote", "program", f.get("program"), "note", f.get("note"), "rating", f.get("rating")) != null;
            if (ok) {
                ui.ok("Impact note saved.");
            }
            return ok;
        },
            field("program", "Program", Type.TEXT, true),
            field("note", "What changed for the beneficiaries?", Type.TEXTAREA, true),
            field("rating", "Rating (1-5)", Type.WHOLE, true, "4", 1, 5));
    }

    // ---------------------------------------------------------------- users, messages and channel

    public void showUsers() {
        current = this::showUsers;
        List<User> users = ui.list("users");
        TableView<User> table = Ui.table(users,
            col("Username", 160, User::getUsername),
            col("Email", 230, User::getEmail),
            col("Role", 85, u -> u.getRole().name()),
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
                ? "Resend API connected — emails will be delivered externally and saved to inbox."
                : "Local inbox mode — RESEND_API_KEY is not set; messages are saved to the user's in-app inbox silently.",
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
                ui.ok("Messages now go out by " + selectedChannel);
            }
        });

        Button sendMsgBtn = Toolbar.primary("Send message", e -> selected(table).ifPresentOrElse(u -> ui.form("Message to " + u.getUsername(), f -> {
            boolean ok = ui.run("sendMessage", "userId", u.getId(), "text", f.get("text"));
            if (ok) {
                if ("EMAIL".equalsIgnoreCase(channel.getValue())) {
                    showEmailResult(EMAIL_STATUS_CHECKS);
                } else {
                    ui.ok("Sent by " + channel.getValue() + ".");
                }
            }
            return ok;
        }, field("text", "Message", Type.TEXTAREA, true)), this::selectFirst));
        sendMsgBtn.setGraphic(Ui.icon(Ui.ICON_SEND, 14));
        sendMsgBtn.setGraphicTextGap(7);

        HBox userActions = Toolbar.whenSelected(table,
            Toolbar.ghost("Make admin / user", e -> selected(table).ifPresentOrElse(u -> {
                String role = u.getRole() == Role.ADMIN ? "USER" : "ADMIN";
                if (ui.confirm("Change role", "Make " + u.getUsername() + " a " + role + "?")
                        && ui.run("manageUser", "user", u, "role", role)) {
                    ui.ok(u.getUsername() + " is now " + role + ".");
                }
            }, this::selectFirst)),
            Toolbar.ghost("Enable / disable", e -> selected(table).ifPresentOrElse(u -> {
                boolean sure = !u.isActive() || ui.confirm("Disable account", u.getUsername() + " will not be able to log in. Continue?");
                if (sure && ui.run("manageUser", "user", u, "active", !u.isActive())) {
                    ui.ok(u.getUsername() + (u.isActive() ? " disabled." : " enabled."));
                }
            }, this::selectFirst)),
            sendMsgBtn);

        HBox channelControls = new HBox(10, resendStatus, channel);
        channelControls.setAlignment(Pos.CENTER_RIGHT);

        shell.show("Users & messages", "Users & messages", "Manage accounts, roles, and outgoing notifications",
            Ui.sectionWithActions("Accounts", userActions, table),
            Ui.inlinePanel("Messaging Channel",
                "Choose how outgoing notifications and messages are delivered",
                channelControls));
    }

    /** How many times (every 300 ms) to look at the email status while it is still being sent: about 10 seconds. */
    private static final int EMAIL_STATUS_CHECKS = 34;

    /**
     * The email is sent on a background thread, so its status is "SENDING" at first.
     * Look again every 300 ms until it is known, then show the matching message.
     */
    private void showEmailResult(int checksLeft) {
        String status = ui.ask("lastEmailStatus");
        if ("SENDING".equals(status) && checksLeft > 0) {
            PauseTransition wait = new PauseTransition(Duration.millis(300));
            wait.setOnFinished(e -> showEmailResult(checksLeft - 1));
            wait.play();
            return;
        }
        if ("SENT".equals(status)) {
            ui.ok("Email delivered via Resend and saved to inbox.");
        } else if ("SKIPPED_NO_API_KEY".equals(status)) {
            ui.ok("Saved to in-app inbox (no Resend API key configured — external email skipped).");
        } else if ("SKIPPED_LOCAL_ADDRESS".equals(status)) {
            ui.ok("Saved to in-app inbox (local address — external email skipped).");
        } else if (status != null && status.startsWith("FAILED:")) {
            ui.info("Saved to in-app inbox (Resend delivery failed: " + status + ").");
        } else if ("SENDING".equals(status)) {
            ui.info("Saved to inbox. The email is still being sent.");
        } else {
            ui.ok("Sent by EMAIL.");
        }
    }

    // ---------------------------------------------------------------- lookup tables

    private String lookupTable = "event_types";

    public void showLookups() {
        current = this::showLookups;
        ComboBox<String> tableChoice = new ComboBox<>();
        Ui.attachDarkPopupSync(tableChoice);
        Map<String, String> tables = Map.of("Event types", "event_types", "Skills", "skills", "Need types", "need_types");
        tableChoice.getItems().setAll("Event types", "Skills", "Need types");
        tableChoice.setValue(tables.entrySet().stream().filter(e -> e.getValue().equals(lookupTable)).findFirst().orElseThrow().getKey());
        tableChoice.setOnAction(e -> {
            lookupTable = tables.get(tableChoice.getValue());
            showLookups();
        });
        List<Object> rows = ui.list("lookups", "table", lookupTable);
        TableView<Object> table = Ui.table(rows, col("Name", 340, Object::toString));

        HBox lookupSelectionActions = Toolbar.whenSelected(table,
            Toolbar.ghost("Rename", e -> selected(table).ifPresentOrElse(r -> ui.form("Rename", f -> {
                boolean ok = ui.run("updateLookup", "table", lookupTable, "id", lookupId(r), "name", f.get("name"));
                if (ok) {
                    ui.ok("Renamed.");
                }
                return ok;
            }, field("name", "New name", Type.TEXT, true, r.toString())), this::selectFirst)),
            Toolbar.iconDanger(Ui.ICON_TRASH, "Delete", e -> selected(table).ifPresentOrElse(r -> {
                if (ui.confirm("Delete", "Delete '" + r + "'?") && ui.run("deleteLookup", "table", lookupTable, "id", lookupId(r))) {
                    ui.ok("Deleted.");
                }
            }, this::selectFirst)));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox filterBar = new HBox(12, tableChoice, spacer, lookupSelectionActions);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setMinHeight(34);

        shell.show("Lookup tables", "Lookup tables", "Manage event types, volunteer skills, and beneficiary need categories",
            new VBox(10, filterBar, table));
        setPageHeaderActions(null, Toolbar.primary("Add", e -> ui.form("Add", f -> {
            boolean ok = ui.run("addLookup", "table", lookupTable, "name", f.get("name"));
            if (ok) {
                ui.ok("Added.");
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
            col("Who", 90, a -> a.userId() == 0 ? "System" : names.getOrDefault(a.userId(), "#" + a.userId())),
            col("What happened", 440, AuditLog::action));
        shell.show("Audit log", "Audit log", "System and event activity log, newest first", auditTable);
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
