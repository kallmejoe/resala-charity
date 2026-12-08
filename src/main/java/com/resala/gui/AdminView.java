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
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.gui.components.FormDialog.Type;
import com.resala.gui.components.Toolbar;
import com.resala.payment.Payment;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.resala.gui.Ui.col;
import static com.resala.gui.Ui.field;

/** The ADMIN pages: donations, events, volunteers, beneficiaries, users, lookup tables, audit log, undo. */
public class AdminView {

    private final Ui ui;
    private final Shell shell;
    private final Button undoButton;
    private Runnable current;

    public AdminView(Ui ui, User user, Runnable onLogout) {
        this.ui = ui;
        this.shell = new Shell(user, onLogout);
        shell.addNav("Dashboard", this::showDashboard);
        shell.addNav("Donations", this::manageDonations);
        shell.addNav("Events", this::manageEvents);
        shell.addNav("Volunteers", this::manageVolunteers);
        shell.addNav("Beneficiaries", this::manageBeneficiaries);
        shell.addNav("Users & messages", this::showUsers);
        shell.addNav("Lookup tables", this::showLookups);
        shell.addNav("Audit log", this::showAuditLog);
        undoButton = shell.addFooterButton("Undo", this::undoLastAction);
        showDashboard();
    }

    public Region getRoot() {
        return shell.getRoot();
    }

    public void refresh() {
        String next = ui.ask("nextUndo");
        undoButton.setText(next == null ? "Undo" : "Undo: " + next);
        undoButton.setDisable(next == null);
        if (current != null) {
            current.run();
        }
    }

    public void undoLastAction() {
        String undone = ui.ask("undo");
        if (undone != null) {
            ui.ok("Undone: " + undone);
        }
    }

    // ---------------------------------------------------------------- dashboard and reports

    public void showDashboard() {
        current = this::showDashboard;
        Double raised = ui.ask("totalRaised");
        shell.show("Dashboard", "Dashboard", "Resala at a glance",
            Ui.stats("Raised", Ui.money(raised == null ? 0 : raised),
                "Donors", String.valueOf(ui.list("listDonors").size()),
                "Events", String.valueOf(ui.list("listEvents").size()),
                "Volunteers", String.valueOf(ui.list("listVolunteers").size()),
                "Beneficiaries", String.valueOf(ui.list("listBeneficiaries").size())),
            Ui.card("Reports",
                Ui.hint("All three reports follow the same steps (header, title, body, totals, footer)."),
                Toolbar.of(
                    Toolbar.primary("Donation report", e -> report("DONATIONS")),
                    Toolbar.ghost("Volunteer report", e -> report("VOLUNTEERS")),
                    Toolbar.ghost("Impact report", e -> report("IMPACT")))));
        refreshUndoLabel();
    }

    private void report(String type) {
        String text = ui.ask("report", "type", type);
        if (text != null) {
            ui.preview("Report", text);
        }
    }

    private void refreshUndoLabel() {
        String next = ui.ask("nextUndo");
        undoButton.setText(next == null ? "Undo" : "Undo: " + next);
        undoButton.setDisable(next == null);
    }

    // ---------------------------------------------------------------- donations

    public void manageDonations() {
        current = this::manageDonations;
        List<Donor> donors = ui.list("listDonors");
        Map<Long, String> names = donors.stream().collect(Collectors.toMap(Donor::getId, Donor::getName));
        TableView<Donor> donorTable = Ui.table(donors,
            col("Name", 200, Donor::getName), col("Email", 200, d -> nz(d.getEmail())), col("Phone", 130, d -> nz(d.getPhone())));
        TableView<Donation> donationTable = Ui.table(ui.list("allDonations"),
            col("Date", 100, d -> d.getDate().toString()),
            col("Donor", 160, d -> names.getOrDefault(d.getDonorId(), "#" + d.getDonorId())),
            col("Donation", 300, Donation::describe),
            col("Status", 100, d -> d.getStatus().name()));
        TableView<Payment> paymentTable = Ui.table(ui.list("paymentHistory"),
            col("Payment", 80, p -> "#" + p.getId()), col("Donation", 80, p -> "#" + p.getDonationId()),
            col("Amount", 120, p -> Ui.money(p.getAmount())), col("Fee", 100, p -> Ui.money(p.getFee())),
            col("Method", 90, Payment::getMethodName), col("Status", 90, p -> p.getStatus().name()));

        shell.show("Donations", "Donations", "Donors, donations (online, check, in-kind), receipts and payments",
            Ui.card("Donors", Toolbar.of(
                Toolbar.primary("Add donor", e -> donorForm(null)),
                Toolbar.ghost("Edit", e -> selected(donorTable).ifPresentOrElse(this::donorForm, this::selectFirst)),
                Toolbar.danger("Delete", e -> selected(donorTable).ifPresentOrElse(d -> {
                    if (ui.confirm("Delete donor", "Delete " + d.getName() + "?") && ui.run("deleteDonor", "id", d.getId())) {
                        ui.ok("Donor deleted.");
                    }
                }, this::selectFirst)),
                Toolbar.ghost("Yearly statement", e -> selected(donorTable).ifPresentOrElse(d -> {
                    String text = ui.ask("yearlyStatement", "donorId", d.getId(), "year", LocalDate.now().getYear());
                    if (text != null) {
                        ui.preview("Yearly statement", text);
                    }
                }, this::selectFirst))), donorTable),
            Ui.card("Donations", Toolbar.of(
                Toolbar.primary("Record donation", e -> recordDonation(donors)),
                Toolbar.ghost("Receipt", e -> selected(donationTable).ifPresentOrElse(this::receiptForm, this::selectFirst)),
                Toolbar.danger("Cancel pending", e -> selected(donationTable).ifPresentOrElse(d -> {
                    if (ui.run("cancelDonation", "donationId", d.getId())) {
                        ui.ok("Donation cancelled.");
                    }
                }, this::selectFirst))), donationTable),
            Ui.card("Payments", paymentTable));
    }

    private void donorForm(Donor existing) {
        ui.form(existing == null ? "Add donor" : "Edit donor",
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("email", "Email", Type.TEXT, false, existing == null ? "" : nz(existing.getEmail())),
            field("phone", "Phone", Type.TEXT, false, existing == null ? "" : nz(existing.getPhone()))
        ).ifPresent(f -> {
            boolean ok = existing == null
                ? ui.ask("addDonor", "name", f.get("name"), "email", f.get("email"), "phone", f.get("phone")) != null
                : ui.run("updateDonor", "id", existing.getId(), "name", f.get("name"), "email", f.get("email"), "phone", f.get("phone"));
            if (ok) {
                ui.ok("Donor saved.");
            }
        });
    }

    private void recordDonation(List<Donor> donors) {
        if (donors.isEmpty()) {
            ui.info("Add a donor first.");
            return;
        }
        ui.form("Record donation (can be undone)",
            field("donor", "Donor", Type.COMBO, true, donors.stream().map(Donor::toString).toList()),
            field("type", "Type", Type.COMBO, true, List.of("CHECK", "IN_KIND", "ONLINE")),
            field("amount", "Amount / estimated value (EGP)", Type.NUMBER, true),
            field("checkNumber", "Check number (checks)", Type.TEXT, false),
            field("bankName", "Bank (checks)", Type.TEXT, false),
            field("item", "Items (in-kind)", Type.TEXT, false),
            field("quantity", "Quantity (in-kind)", Type.NUMBER, false)
        ).ifPresent(f -> {
            Donor donor = Ui.pick(donors, f.get("donor"));
            Donation d = ui.ask("donate", "type", f.get("type"), "donorId", donor.getId(), "amount", f.get("amount"),
                "checkNumber", f.get("checkNumber"), "bankName", f.get("bankName"), "item", f.get("item"), "quantity", f.get("quantity"));
            if (d != null) {
                ui.ok("Recorded: " + d.describe());
            }
        });
    }

    private void receiptForm(Donation d) {
        ui.form("Receipt for donation #" + d.getId(),
            field("tax", "Add the tax section", Type.CHECKBOX, false, "Tax section"),
            field("thanks", "Add a thank-you note", Type.CHECKBOX, false, "Thank-you note")
        ).ifPresent(f -> {
            String text = ui.ask("receipt", "donationId", d.getId(), "tax", f.get("tax"), "thanks", f.get("thanks"));
            if (text != null) {
                ui.preview("Receipt", text);
            }
        });
    }

    // ---------------------------------------------------------------- events

    public void manageEvents() {
        current = this::manageEvents;
        List<Event> events = ui.list("listEvents");
        TableView<Event> eventTable = Ui.table(events,
            col("Event", 220, Event::getTitle), col("Date", 100, e -> e.getDate().toString()),
            col("Where", 130, e -> nz(e.getLocation())), col("Type", 110, e -> e.getType() == null ? "" : e.getType().name()),
            col("Capacity", 80, e -> String.valueOf(e.getCapacity())), col("State", 100, Event::getStatus));
        TableView<EventRegistration> regTable = Ui.table(List.of(),
            col("Ticket", 140, EventRegistration::ticketCode), col("User", 80, r -> "#" + r.userId()),
            col("Attended", 90, r -> r.attended() ? "yes" : ""));
        eventTable.getSelectionModel().selectedItemProperty().addListener((o, a, e) ->
            regTable.getItems().setAll(e == null ? List.of() : ui.<EventRegistration>list("registrationsFor", "eventId", e.getId())));

        shell.show("Events", "Events", "Planned -> Open -> Ongoing -> Completed; attendees are told about every change",
            Ui.card("Events", Toolbar.of(
                Toolbar.primary("New event", e -> eventForm(null)),
                Toolbar.ghost("Edit", e -> selected(eventTable).ifPresentOrElse(this::eventForm, this::selectFirst)),
                Toolbar.ghost("Open", e -> eventAction(eventTable, "openEvent", "Registration is open.")),
                Toolbar.ghost("Start", e -> eventAction(eventTable, "startEvent", "Event started.")),
                Toolbar.ghost("Complete", e -> eventAction(eventTable, "completeEvent", "Event completed.")),
                Toolbar.ghost("Send reminder", e -> eventAction(eventTable, "sendReminder", "Reminder sent to attendees.")),
                Toolbar.danger("Delete", e -> selected(eventTable).ifPresentOrElse(ev -> {
                    if (ui.confirm("Delete event", "Delete " + ev.getTitle() + "? Attendees will be told.")) {
                        eventAction(eventTable, "deleteEvent", "Event deleted.");
                    }
                }, this::selectFirst))), eventTable),
            Ui.card("Registrations of the selected event", Toolbar.of(Toolbar.ghost("Mark attended", e ->
                selected(regTable).ifPresentOrElse(r -> {
                    if (ui.run("markAttended", "registrationId", r.id())) {
                        ui.ok("Attendance saved.");
                    }
                }, this::selectFirst))), regTable));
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
        ui.form(existing == null ? "New event" : "Edit event (attendees will be told)",
            field("title", "Title", Type.TEXT, true, existing == null ? "" : existing.getTitle()),
            field("date", "Date", Type.DATE, true, existing == null ? LocalDate.now().plusDays(7) : existing.getDate()),
            field("location", "Location", Type.TEXT, false, existing == null ? "" : nz(existing.getLocation())),
            field("capacity", "Capacity", Type.NUMBER, true, existing == null ? "50" : String.valueOf(existing.getCapacity())),
            field("type", "Type", Type.COMBO, false, types.stream().map(EventType::toString).toList())
        ).ifPresent(f -> {
            EventType type = Ui.pick(types, f.get("type"));
            Object[] values = {"title", f.get("title"), "date", f.get("date"), "location", f.get("location"),
                "capacity", f.get("capacity"), "type", type, "id", existing == null ? 0 : existing.getId()};
            boolean ok = existing == null ? ui.ask("createEvent", values) != null : ui.run("updateEvent", values);
            if (ok) {
                ui.ok("Event saved.");
            }
        });
    }

    // ---------------------------------------------------------------- volunteers

    public void manageVolunteers() {
        current = this::manageVolunteers;
        List<Volunteer> volunteers = ui.list("listVolunteers");
        List<Event> events = ui.list("listEvents");
        TableView<Volunteer> volTable = Ui.table(volunteers,
            col("Name", 170, Volunteer::getName), col("Phone", 120, v -> nz(v.getPhone())),
            col("Skills", 170, v -> v.getSkills().stream().map(Skill::name).collect(Collectors.joining(", "))),
            col("Prefers", 140, v -> v.getPreferredTypes().stream().map(EventType::name).collect(Collectors.joining(", "))),
            col("Available", 80, v -> v.isAvailable() ? "yes" : "no"), col("Hours", 70, v -> String.valueOf(v.getTotalHours())));
        TableView<VolunteerAssignment> assignTable = Ui.table(List.of(),
            col("Event", 220, a -> events.stream().filter(e -> e.getId() == a.eventId()).map(Event::toString).findFirst().orElse("#" + a.eventId())),
            col("Task", 160, VolunteerAssignment::task), col("Hours", 70, a -> String.valueOf(a.hours())));
        volTable.getSelectionModel().selectedItemProperty().addListener((o, a, v) ->
            assignTable.getItems().setAll(v == null ? List.of() : ui.<VolunteerAssignment>list("assignmentsOf", "volunteerId", v.getId())));

        shell.show("Volunteers", "Volunteers", "Assign qualified volunteers, log hours, issue certificates at "
                + Certificate.REQUIRED_HOURS + " hours",
            Ui.card("Volunteers", Toolbar.of(
                Toolbar.primary("Add volunteer", e -> volunteerForm(null)),
                Toolbar.ghost("Edit", e -> selected(volTable).ifPresentOrElse(this::volunteerForm, this::selectFirst)),
                Toolbar.ghost("Assign to event", e -> selected(volTable).ifPresentOrElse(v -> assignForm(v, events), this::selectFirst)),
                Toolbar.ghost("Certificate", e -> selected(volTable).ifPresentOrElse(v -> {
                    Certificate c = ui.ask("certificate", "volunteerId", v.getId());
                    if (c != null) {
                        ui.preview("Certificate", c.text());
                    }
                }, this::selectFirst)),
                Toolbar.danger("Delete", e -> selected(volTable).ifPresentOrElse(v -> {
                    if (ui.confirm("Delete volunteer", "Delete " + v.getName() + "?") && ui.run("deleteVolunteer", "id", v.getId())) {
                        ui.ok("Volunteer deleted.");
                    }
                }, this::selectFirst))), volTable),
            Ui.card("Assignments of the selected volunteer", Toolbar.of(Toolbar.ghost("Log hours", e ->
                selected(assignTable).ifPresentOrElse(a -> ui.form("Log hours",
                        field("hours", "Hours worked", Type.NUMBER, true)).ifPresent(f -> {
                    if (ui.run("logHours", "assignmentId", a.id(), "hours", f.get("hours"))) {
                        ui.ok("Hours logged.");
                    }
                }), this::selectFirst))), assignTable));
    }

    private void volunteerForm(Volunteer existing) {
        List<Skill> skills = ui.list("skills");
        List<EventType> types = ui.list("eventTypes");
        ui.form(existing == null ? "Add volunteer" : "Edit volunteer",
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("phone", "Phone", Type.TEXT, false, existing == null ? "" : nz(existing.getPhone())),
            field("skill", "Main skill", Type.COMBO, false, skills.stream().map(Skill::toString).toList()),
            field("preference", "Preferred kind of event", Type.COMBO, false, types.stream().map(EventType::toString).toList()),
            field("available", "Available", Type.CHECKBOX, false, "Available for assignments")
        ).ifPresent(f -> {
            Skill skill = Ui.pick(skills, f.get("skill"));
            EventType pref = Ui.pick(types, f.get("preference"));
            Object[] values = {"id", existing == null ? 0 : existing.getId(), "name", f.get("name"), "phone", f.get("phone"),
                "available", f.get("available"),
                "skills", skill == null && existing != null ? existing.getSkills() : skill == null ? List.of() : skill,
                "preferences", pref == null && existing != null ? existing.getPreferredTypes() : pref == null ? List.of() : pref};
            boolean ok = existing == null ? ui.ask("addVolunteer", values) != null : ui.run("updateVolunteer", values);
            if (ok) {
                ui.ok("Volunteer saved.");
            }
        });
    }

    private void assignForm(Volunteer v, List<Event> events) {
        List<Event> active = events.stream().filter(e -> !e.getStatus().equals("COMPLETED")).toList();
        ui.form("Assign " + v.getName() + " (can be undone)",
            field("event", "Event", Type.COMBO, true, active.stream().map(Event::toString).toList()),
            field("task", "Task", Type.TEXT, false, "General help")
        ).ifPresent(f -> {
            Event e = Ui.pick(active, f.get("event"));
            if (ui.ask("assignVolunteer", "volunteerId", v.getId(), "eventId", e.getId(), "task", f.get("task")) != null) {
                ui.ok(v.getName() + " assigned to " + e.getTitle() + ".");
            }
        });
    }

    // ---------------------------------------------------------------- beneficiaries

    public void manageBeneficiaries() {
        current = this::manageBeneficiaries;
        List<Beneficiary> people = ui.list("listBeneficiaries");
        TableView<Beneficiary> table = Ui.table(people,
            col("Name", 180, Beneficiary::getName), col("Family", 70, b -> String.valueOf(b.getFamilySize())),
            col("Needs", 110, b -> b.getNeedType() == null ? "" : b.getNeedType().name()),
            col("Need level", 90, b -> b.getNeedLevel() + "/5"), col("Since", 100, b -> b.getRegisteredOn().toString()));
        TableView<Distribution> history = Ui.table(List.of(),
            col("Date", 100, d -> d.date().toString()), col("Aid", 140, Distribution::item),
            col("Quantity", 80, d -> String.valueOf(d.quantity())));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) ->
            history.getItems().setAll(b == null ? List.of() : ui.<Distribution>list("aidHistory", "beneficiaryId", b.getId())));

        List<DistributionPolicy> policies = ui.list("policies");
        ComboBox<String> policyBox = new ComboBox<>();
        policyBox.getItems().setAll(policies.stream().map(DistributionPolicy::getName).toList());
        policyBox.setValue(ui.ask("policyName"));
        policyBox.setOnAction(e -> {
            if (policyBox.getValue() != null && ui.run("setPolicy", "policy", policyBox.getValue())) {
                ui.ok("Distribution policy: " + policyBox.getValue());
            }
        });

        shell.show("Beneficiaries", "Beneficiaries", "Who needs what, what they received, and the impact of our programs",
            Ui.card("Beneficiaries", Toolbar.of(
                Toolbar.primary("Add", e -> beneficiaryForm(null)),
                Toolbar.ghost("Edit", e -> selected(table).ifPresentOrElse(this::beneficiaryForm, this::selectFirst)),
                Toolbar.ghost("Give aid", e -> selected(table).ifPresentOrElse(this::giveAidForm, this::selectFirst)),
                Toolbar.danger("Delete", e -> selected(table).ifPresentOrElse(b -> {
                    if (ui.confirm("Delete beneficiary", "Delete " + b.getName() + "?") && ui.run("deleteBeneficiary", "id", b.getId())) {
                        ui.ok("Beneficiary deleted.");
                    }
                }, this::selectFirst))), table),
            Ui.card("Aid history of the selected beneficiary", history),
            Ui.card("Distribute to everyone who needs it",
                Ui.hint("Pick how items are split, then distribute. Nobody gets the same aid twice within 30 days."),
                new HBox(10, policyBox, Toolbar.primary("Distribute...", e -> distributeForm()))),
            Ui.card("Program impact", Toolbar.of(
                Toolbar.primary("Add impact note", e -> impactForm()),
                Toolbar.ghost("Impact report", e -> report("IMPACT")))));
    }

    private void beneficiaryForm(Beneficiary existing) {
        List<NeedType> needs = ui.list("needTypes");
        ui.form(existing == null ? "Add beneficiary" : "Edit beneficiary",
            field("name", "Name", Type.TEXT, true, existing == null ? "" : existing.getName()),
            field("familySize", "Family size", Type.NUMBER, true, existing == null ? "1" : String.valueOf(existing.getFamilySize())),
            field("needType", "Main need", Type.COMBO, true, needs.stream().map(NeedType::toString).toList()),
            field("needLevel", "Need level (1 low - 5 urgent)", Type.NUMBER, true, existing == null ? "3" : String.valueOf(existing.getNeedLevel()))
        ).ifPresent(f -> {
            Object[] values = {"id", existing == null ? 0 : existing.getId(), "name", f.get("name"), "familySize", f.get("familySize"),
                "needType", Ui.pick(needs, f.get("needType")), "needLevel", f.get("needLevel")};
            boolean ok = existing == null ? ui.ask("addBeneficiary", values) != null : ui.run("updateBeneficiary", values);
            if (ok) {
                ui.ok("Beneficiary saved.");
            }
        });
    }

    private void giveAidForm(Beneficiary b) {
        List<NeedType> needs = ui.list("needTypes");
        ui.form("Give aid to " + b.getName() + " (can be undone)",
            field("item", "Kind of aid", Type.COMBO, true, needs.stream().map(NeedType::toString).toList()),
            field("quantity", "Quantity", Type.NUMBER, true, "1")
        ).ifPresent(f -> {
            if (ui.ask("giveAid", "beneficiaryId", b.getId(), "item", f.get("item"), "quantity", f.get("quantity")) != null) {
                ui.ok("Aid recorded.");
            }
        });
    }

    private void distributeForm() {
        List<NeedType> needs = ui.list("needTypes");
        ui.form("Distribute",
            field("item", "Kind of aid", Type.COMBO, true, needs.stream().map(NeedType::toString).toList()),
            field("quantity", "Total units available", Type.NUMBER, true)
        ).ifPresent(f -> {
            List<Distribution> given = ui.ask("distribute", "item", f.get("item"), "quantity", f.get("quantity"));
            if (given != null) {
                ui.ok("Given to " + given.size() + " beneficiaries.");
            }
        });
    }

    private void impactForm() {
        ui.form("Impact note",
            field("program", "Program", Type.TEXT, true),
            field("note", "What changed for the beneficiaries?", Type.TEXTAREA, true),
            field("rating", "Rating (1-5)", Type.NUMBER, true, "4")
        ).ifPresent(f -> {
            if (ui.ask("addImpactNote", "program", f.get("program"), "note", f.get("note"), "rating", f.get("rating")) != null) {
                ui.ok("Impact note saved.");
            }
        });
    }

    // ---------------------------------------------------------------- users, messages and channel

    public void showUsers() {
        current = this::showUsers;
        List<User> users = ui.list("users");
        TableView<User> table = Ui.table(users,
            col("Username", 150, User::getUsername), col("Email", 220, User::getEmail),
            col("Role", 80, u -> u.getRole().name()), col("Active", 70, u -> u.isActive() ? "yes" : "no"));
        ComboBox<String> channel = new ComboBox<>();
        channel.getItems().setAll("EMAIL", "SMS", "SOCIAL");
        channel.setValue(ui.ask("channel"));
        channel.setOnAction(e -> {
            if (ui.run("setChannel", "channel", channel.getValue())) {
                ui.ok("Messages now go out by " + channel.getValue());
            }
        });
        shell.show("Users & messages", "Users & messages", "Accounts, roles and messaging (CR7: one message screen)",
            Ui.card("Users", Toolbar.of(
                Toolbar.ghost("Make admin / user", e -> selected(table).ifPresentOrElse(u -> {
                    String role = u.getRole() == Role.ADMIN ? "USER" : "ADMIN";
                    if (ui.run("manageUser", "user", u, "role", role)) {
                        ui.ok(u.getUsername() + " is now " + role + ".");
                    }
                }, this::selectFirst)),
                Toolbar.ghost("Enable / disable", e -> selected(table).ifPresentOrElse(u -> {
                    if (ui.run("manageUser", "user", u, "active", !u.isActive())) {
                        ui.ok(u.getUsername() + (u.isActive() ? " disabled." : " enabled."));
                    }
                }, this::selectFirst)),
                Toolbar.primary("Send message", e -> selected(table).ifPresentOrElse(u -> ui.form("Message to " + u.getUsername(),
                        field("text", "Message", Type.TEXTAREA, true)).ifPresent(f -> {
                    if (ui.run("sendMessage", "userId", u.getId(), "text", f.get("text"))) {
                        ui.ok("Sent by " + channel.getValue() + ".");
                    }
                }), this::selectFirst))), table),
            Ui.card("Channel", Ui.hint("Switch how every message is delivered (email, SMS or social media)."), channel));
    }

    // ---------------------------------------------------------------- lookup tables

    private String lookupTable = "event_types";

    public void showLookups() {
        current = this::showLookups;
        ComboBox<String> tableChoice = new ComboBox<>();
        Map<String, String> tables = Map.of("Event types", "event_types", "Skills", "skills", "Need types", "need_types");
        tableChoice.getItems().setAll("Event types", "Skills", "Need types");
        tableChoice.setValue(tables.entrySet().stream().filter(e -> e.getValue().equals(lookupTable)).findFirst().orElseThrow().getKey());
        tableChoice.setOnAction(e -> {
            lookupTable = tables.get(tableChoice.getValue());
            showLookups();
        });
        List<Object> rows = ui.list("lookups", "table", lookupTable);
        TableView<Object> table = Ui.table(rows, col("Name", 300, Object::toString));
        shell.show("Lookup tables", "Lookup tables", "Staff keep these lists up to date themselves (CR6)",
            Ui.card("Lookup table", tableChoice, Toolbar.of(
                Toolbar.primary("Add", e -> ui.form("Add", field("name", "Name", Type.TEXT, true)).ifPresent(f -> {
                    if (ui.run("addLookup", "table", lookupTable, "name", f.get("name"))) {
                        ui.ok("Added.");
                    }
                })),
                Toolbar.ghost("Rename", e -> selected(table).ifPresentOrElse(r -> ui.form("Rename",
                        field("name", "New name", Type.TEXT, true, r.toString())).ifPresent(f -> {
                    if (ui.run("updateLookup", "table", lookupTable, "id", lookupId(r), "name", f.get("name"))) {
                        ui.ok("Renamed.");
                    }
                }), this::selectFirst)),
                Toolbar.danger("Delete", e -> selected(table).ifPresentOrElse(r -> {
                    if (ui.confirm("Delete", "Delete '" + r + "'?") && ui.run("deleteLookup", "table", lookupTable, "id", lookupId(r))) {
                        ui.ok("Deleted.");
                    }
                }, this::selectFirst))), table));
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
        shell.show("Audit log", "Audit log", "Every admin change and event change, newest first",
            Ui.card("Audit log", Ui.table(ui.<AuditLog>list("auditLog"),
                col("When", 160, AuditLog::time), col("What happened", 620, AuditLog::action))));
    }

    // ---------------------------------------------------------------- helpers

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
