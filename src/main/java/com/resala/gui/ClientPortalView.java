package com.resala.gui;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.auth.User;
import com.resala.donation.Donation;
import com.resala.donation.DonationStatus;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.gui.components.FormDialog.Type;
import com.resala.gui.components.Toolbar;
import com.resala.notification.Message;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import javafx.scene.control.TableView;
import javafx.scene.layout.Region;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static com.resala.gui.Ui.col;
import static com.resala.gui.Ui.field;

/** The USER control panel: my donations, events, volunteering and inbox. Every action goes to the Controller. */
public class ClientPortalView {

    private final Ui ui;
    private final Shell shell;
    private Runnable current;
    private TableView<Donation> donationTable;
    private TableView<Event> openEventTable;

    public ClientPortalView(Ui ui, User user, Runnable onLogout) {
        this(ui, user, onLogout, () -> false, () -> {});
    }

    public ClientPortalView(Ui ui, User user, Runnable onLogout, BooleanSupplier isDarkTheme, Runnable onToggleTheme) {
        this.ui = ui;
        this.shell = new Shell(user, onLogout, isDarkTheme, onToggleTheme);
        shell.addNav("My donations", this::showMyDonations);
        shell.addNav("Events", this::showMyEvents);
        shell.addNav("Volunteering", this::showMyHours);
        shell.addNav("Inbox", this::showInbox);
        showMyDonations();
    }

    public void syncTheme() {
        shell.syncTheme();
    }

    public Region getRoot() {
        return shell.getRoot();
    }

    /** Called when the model changes: rebuild the screen that is showing. */
    public void refresh() {
        if (current != null) {
            current.run();
        }
    }

    // ---------------------------------------------------------------- donations

    public void showMyDonations() {
        current = this::showMyDonations;
        List<Donation> mine = ui.list("myDonations");
        double given = mine.stream().filter(d -> d.getStatus() == DonationStatus.PAID).mapToDouble(Donation::getAmount).sum();
        long pending = mine.stream().filter(d -> d.getStatus() == DonationStatus.PENDING).count();
        donationTable = Ui.table(mine,
            col("Date", 100, d -> d.getDate().toString()),
            col("Donation", 320, Donation::describe),
            col("Status", 100, d -> d.getStatus().name()));
        shell.show("My donations", "My donations", "Give online, pay, and download receipts",
            Ui.stats("Given so far", Ui.money(given), "Waiting for payment", String.valueOf(pending), "Donations", String.valueOf(mine.size())),
            Ui.card("Donations",
                Toolbar.of(Toolbar.primary("Donate", e -> donateForm()), Toolbar.ghost("Pay selected", e -> payForm()),
                    Toolbar.ghost("Receipt", e -> receipt()), Toolbar.ghost("Yearly statement", e -> statement())),
                donationTable));
    }

    public void donateForm() {
        Optional<Map<String, Object>> form = ui.form("Donate online",
            field("amount", "Amount (EGP)", Type.NUMBER, true),
            field("campaign", "For a campaign (optional)", Type.COMBO, false, campaigns()));
        form.ifPresent(f -> {
            com.resala.donation.Donor me = ui.ask("myDonor");
            if (me == null) {
                return;
            }
            Event campaign = Ui.pick(ui.<Event>list("listEvents"), f.get("campaign"));
            Donation d = ui.ask("donate", "type", "ONLINE", "donorId", me.getId(), "amount", f.get("amount"),
                "campaignEventId", campaign == null ? 0 : campaign.getId());
            if (d != null) {
                ui.ok("Donation recorded. Now pay it to complete it.");
                payFor(d);
            }
        });
    }

    public void payForm() {
        Donation selected = donationTable == null ? null : donationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            ui.info("Select a donation that is waiting for payment.");
            return;
        }
        payFor(selected);
    }

    private void payFor(Donation donation) {
        List<PaymentMethod> methods = ui.list("paymentMethods");
        Optional<Map<String, Object>> form = ui.form(String.format("Pay %s", Ui.money(donation.getAmount())),
            field("method", "Method (card 2.75% fee, wallet 1.5%, cash free)", Type.COMBO, true,
                methods.stream().map(PaymentMethod::getName).toList()),
            field("details", "Card number (16 digits) or wallet phone (01...)", Type.TEXT, false));
        form.ifPresent(f -> {
            Payment p = ui.ask("pay", "donationId", donation.getId(), "method", f.get("method"), "details", f.get("details"));
            if (p != null) {
                if (p.isPaid()) {
                    ui.ok(String.format("Paid. Fee %s. Thank you!", Ui.money(p.getFee())));
                } else {
                    ui.info("The payment provider declined the payment.");
                }
            }
        });
    }

    private void receipt() {
        Donation selected = donationTable == null ? null : donationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            ui.info("Select a donation first.");
            return;
        }
        String text = ui.ask("receipt", "donationId", selected.getId(), "tax", true, "thanks", true);
        if (text != null) {
            ui.preview("Receipt", text);
        }
    }

    private void statement() {
        com.resala.donation.Donor me = ui.ask("myDonor");
        if (me != null) {
            String text = ui.ask("yearlyStatement", "donorId", me.getId(), "year", LocalDate.now().getYear());
            if (text != null) {
                ui.preview("Yearly statement", text);
            }
        }
    }

    private List<String> campaigns() {
        return ui.<Event>list("listEvents").stream().map(Event::toString).toList();
    }

    // ---------------------------------------------------------------- events

    public void showMyEvents() {
        current = this::showMyEvents;
        openEventTable = Ui.table(ui.list("openEvents"),
            col("Event", 260, Event::getTitle),
            col("Date", 100, e -> e.getDate().toString()),
            col("Where", 140, e -> e.getLocation() == null ? "" : e.getLocation()),
            col("Type", 120, e -> e.getType() == null ? "" : e.getType().name()));
        List<Event> all = ui.list("listEvents");
        TableView<EventRegistration> mine = Ui.table(ui.list("myRegistrations"),
            col("Event", 260, r -> all.stream().filter(e -> e.getId() == r.eventId()).map(Event::toString).findFirst().orElse("#" + r.eventId())),
            col("Ticket", 140, EventRegistration::ticketCode),
            col("Attended", 90, r -> r.attended() ? "yes" : ""));
        shell.show("Events", "Events", "Register for free; your ticket code is your entry",
            Ui.card("Open for registration", Toolbar.of(Toolbar.primary("Register", e -> registerForEvent())), openEventTable),
            Ui.card("My tickets", mine));
    }

    public void registerForEvent() {
        Event selected = openEventTable == null ? null : openEventTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            ui.info("Select an open event first.");
            return;
        }
        EventRegistration r = ui.ask("registerForEvent", "eventId", selected.getId());
        if (r != null) {
            ui.ok("Registered! Your ticket: " + r.ticketCode());
        }
    }

    // ---------------------------------------------------------------- volunteering

    public void showMyHours() {
        current = this::showMyHours;
        Volunteer me = ui.ask("myVolunteer");
        if (me == null) {
            shell.show("Volunteering", "Volunteering", "Give your time to Resala",
                Ui.card("You are not a volunteer yet",
                    Ui.hint("Tell us your skills and the kind of events you like; the team will assign you to events."),
                    Toolbar.of(Toolbar.primary("Become a volunteer", e -> becomeVolunteer()))));
            return;
        }
        int hours = me.getTotalHours();
        List<Event> all = ui.list("listEvents");
        TableView<VolunteerAssignment> assignments = Ui.table(ui.list("assignmentsOf", "volunteerId", me.getId()),
            col("Event", 260, a -> all.stream().filter(e -> e.getId() == a.eventId()).map(Event::toString).findFirst().orElse("#" + a.eventId())),
            col("Task", 160, VolunteerAssignment::task),
            col("Hours", 80, a -> String.valueOf(a.hours())));
        shell.show("Volunteering", "Volunteering", "Your hours and your certificate",
            Ui.stats("My hours", String.valueOf(hours),
                "Certificate", hours >= Certificate.REQUIRED_HOURS ? "earned" : (Certificate.REQUIRED_HOURS - hours) + " h to go"),
            Ui.card("My assignments", Toolbar.of(Toolbar.primary("Get my certificate", e -> {
                Certificate c = ui.ask("certificate", "volunteerId", me.getId());
                if (c != null) {
                    ui.preview("Certificate", c.text());
                }
            })), assignments));
    }

    private void becomeVolunteer() {
        List<Skill> skills = ui.list("skills");
        List<EventType> types = ui.list("eventTypes");
        ui.form("Become a volunteer",
            field("name", "Full name", Type.TEXT, true),
            field("phone", "Phone", Type.TEXT, false),
            field("skill", "Main skill", Type.COMBO, true, skills.stream().map(Skill::toString).toList()),
            field("preference", "Preferred kind of event (optional)", Type.COMBO, false, types.stream().map(EventType::toString).toList())
        ).ifPresent(f -> {
            Skill skill = Ui.pick(skills, f.get("skill"));
            EventType pref = Ui.pick(types, f.get("preference"));
            if (ui.ask("becomeVolunteer", "name", f.get("name"), "phone", f.get("phone"), "skills", skill,
                    "preferences", pref == null ? List.of() : pref) != null) {
                ui.ok("Welcome to the volunteer team!");
            }
        });
    }

    // ---------------------------------------------------------------- inbox

    public void showInbox() {
        current = this::showInbox;
        List<Message> inbox = ui.list("inbox");
        shell.show("Inbox", "Inbox", "Messages from Resala (thank-yous, event updates, reminders)",
            Ui.card("Messages", Ui.table(inbox,
                col("When", 150, Message::sentAt),
                col("Channel", 80, Message::channel),
                col("Message", 520, Message::text))));
    }
}
