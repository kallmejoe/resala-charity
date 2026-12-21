package com.resala.gui;

import com.resala.core.Db;
import com.resala.facade.ResalaFacade;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.List;

/**
 * Every action of the app, done through the real window like a person would (clicks, typing, picking
 * from lists, confirming), checked on screen and in the database. About 190 checks; a screenshot of
 * each step. It changes the database, so run it on a copy of the demo data (see DemoData):
 *
 *   java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.DemoData target/walk.db
 *   xvfb-run -a java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.gui.GuiWalkthrough \
 *       target/walk.db target/walkthrough target/walkthrough.md
 *
 * Args: <database> <screenshot folder> <report file>. Not a JUnit test: it needs a screen (or xvfb-run).
 */
public class GuiWalkthrough {

    static GuiRobot r;
    static Connection conn;
    static MainWindow window;

    public static void main(String[] args) throws Exception {
        conn = DriverManager.getConnection("jdbc:sqlite:" + args[0]);
        ResalaFacade facade = new ResalaFacade(conn);
        Platform.startup(() -> {
            Stage stage = new Stage();
            stage.setWidth(1280);
            stage.setHeight(780);
            window = new MainWindow(stage, new AppController(facade));
            facade.registerObserver(window);
            window.showLogin();
            stage.show();
            stage.setWidth(1280);
            stage.setHeight(780);
            r = new GuiRobot(stage, new File(args[1]));
        });
        GuiRobot.pause(1200);
        Thread driver = new Thread(() -> {
            try {
                run();
            } catch (Throwable t) {
                r.fail("the test itself crashed: " + t);
                t.printStackTrace();
            }
            try {
                r.writeReport(new File(args[2]));
            } catch (Exception e) {
                e.printStackTrace();
            }
            System.out.println("\nDONE: " + r.failures.size() + " failure(s)");
            Platform.exit();
            System.exit(0);
        });
        driver.start();
    }

    static long count(String sql, Object... p) {
        return Db.count(conn, sql, p);
    }

    // ---------------------------------------------------------------- login screen

    static void login(String user, String pass) {
        List<Node> nodes = r.page();
        GuiRobot.fxDo(() -> {
            for (Node n : nodes) {
                if (n instanceof PasswordField p && "Enter your password".equals(p.getPromptText())) p.setText(pass);
                else if (n instanceof TextField t && "Enter your username".equals(t.getPromptText())) t.setText(user);
            }
        });
        for (Node n : nodes) {
            if (n instanceof Button b && b.getStyleClass().contains("auth-submit-btn") && "Sign In".equals(b.getText())) {
                Platform.runLater(b::fire);
            }
        }
        GuiRobot.pause(1200);
    }

    static String loginBanner() {
        return GuiRobot.fx(() -> {
            for (Node n : GuiRobot.all(r.stage.getScene().getRoot(), new java.util.ArrayList<>())) {
                if (n instanceof Label l && l.getStyleClass().contains("auth-banner-error") && GuiRobot.shown(l)) return l.getText();
            }
            return null;
        });
    }

    static void logout() {
        r.clickTooltip("Log out");
        GuiRobot.pause(500);
    }

    static boolean onAdminPages() {
        return r.pageContainsText("Lookup tables");
    }

    static boolean onUserHome() {
        return !r.page().stream().filter(n -> n.getStyleClass().contains("kiosk-card")).toList().isEmpty();
    }

    static void signUp(String user, String email, String pass, String confirm) {
        List<Node> nodes = r.page();
        for (Node n : nodes) {
            if (n instanceof Button b && b.getStyleClass().contains("auth-tab") && "Create Account".equals(b.getText())) Platform.runLater(b::fire);
        }
        GuiRobot.pause(500);
        List<Node> form = r.page();
        GuiRobot.fxDo(() -> {
            for (Node n : form) {
                if (n instanceof PasswordField p && "At least 4 characters".equals(p.getPromptText())) p.setText(pass);
                else if (n instanceof PasswordField p && "Re-enter your password".equals(p.getPromptText())) p.setText(confirm);
                else if (n instanceof TextField t && "Choose a username".equals(t.getPromptText())) t.setText(user);
                else if (n instanceof TextField t && "you@example.com".equals(t.getPromptText())) t.setText(email);
            }
        });
        for (Node n : form) {
            if (n instanceof Button b && b.getStyleClass().contains("auth-submit-btn") && "Create Account".equals(b.getText()) && GuiRobot.fx(() -> GuiRobot.shown(b))) {
                Platform.runLater(b::fire);
            }
        }
        GuiRobot.pause(1200);
    }

    // ---------------------------------------------------------------- the scenario

    static void run() {
        loginScreen();
        newMember();
        existingMember();
        admin();
        memberSeesTheResults();
    }

    static void loginScreen() {
        r.section("Login and sign-up");
        r.snap("login");
        login("admin", "wrong");
        String banner = loginBanner();
        r.expect(banner != null && !onAdminPages(), "wrong password is refused with a message: " + banner);
        login("", "");
        r.expect(loginBanner() != null, "empty sign-in asks for both fields: " + loginBanner());
        login("old.member", "demo1234");
        r.expect(loginBanner() != null && !onUserHome(), "a disabled account cannot log in: " + loginBanner());
        login("ADMIN", "admin");
        r.expect(onAdminPages(), "login ignores the case of the username (ADMIN)");
        logout();
        r.expect(!onAdminPages(), "log out returns to the login screen");

        signUp("x", "not-an-email", "abcd", "abcd");
        r.expect(loginBanner() != null && loginBanner().contains("email"), "sign-up refuses a bad email: " + loginBanner());
        signUp("x", "x@test.local", "ab", "ab");
        r.expect(loginBanner() != null && loginBanner().contains("4"), "sign-up refuses a short password: " + loginBanner());
        signUp("x", "x@test.local", "abcd", "abce");
        r.expect(loginBanner() != null && loginBanner().contains("match"), "sign-up refuses passwords that differ: " + loginBanner());
        signUp("ahmed.hassan", "new@test.local", "abcd", "abcd");
        r.expect(loginBanner() != null && loginBanner().toLowerCase().contains("taken"), "sign-up refuses a taken username: " + loginBanner());
        r.snap("signup-error");
        signUp("test.member", "test.member@test.local", "test1234", "test1234");
        r.expect(onUserHome(), "a new account is created and lands on the user home");
        r.expect(count("SELECT COUNT(*) FROM users WHERE username = 'test.member' AND role = 'USER'") == 1, "the new account is saved as a USER");
    }

    static void newMember() {
        r.section("New member: home, donate and pay");
        r.snap("user-home-new");
        r.expect(r.pageContainsText("Donations") && r.pageContainsText("Events") && r.pageContainsText("Volunteering"), "home shows the three cards");
        r.expect(r.pageContainsText("No messages yet"), "a new member's inbox is empty");

        List<Node> cards = r.page().stream().filter(n -> n.getStyleClass().contains("kiosk-card")).toList();
        r.clickNode(cards.get(0));
        r.expect("Donate".equals(r.modalTitle()), "the Donations card opens the Donate form");
        r.expect(r.choices("Campaign").stream().noneMatch(c -> c.contains("Winter blankets")), "finished events are not offered as campaigns");
        r.expect(r.choices("Campaign").stream().anyMatch(c -> c.contains("Charity run")), "open events are offered as campaigns");
        r.type("Amount (EGP)", "0");
        r.click("Continue to payment");
        r.expect(r.formError() != null, "an amount of 0 is refused inside the form: " + r.formError());
        r.type("Amount (EGP)", "abc");
        r.click("Continue to payment");
        r.expect(r.fieldMarkedRed(), "letters in the amount are refused before saving");
        r.type("Amount (EGP)", "750");
        r.choose("Campaign", "Charity run");
        r.snap("donate-form");
        r.click("Continue to payment");
        r.expect(r.modalTitle() != null && r.modalTitle().startsWith("Pay"), "the Pay window opens after the form: " + r.modalTitle());
        r.snap("pay-window-cash");
        // switch methods: the fee and total change (Strategy)
        selectRadio("Card");
        r.expect(r.pageContainsText("20.63"), "card fee on 750 EGP is 20.63 EGP (2.75%)");
        r.snap("pay-window-card");
        typePayDetails("1234");
        r.click("Pay now");
        r.expect(r.modal() != null && r.modalTitle().startsWith("Pay"), "a short card number is refused (the Pay window stays open)");
        typePayDetails("4111111111111111");
        r.click("Pay now");
        r.expectToast("Paid 750.00 EGP", "paying by card");
        r.expect(count("SELECT COUNT(*) FROM donations d JOIN donors o ON o.id = d.donor_id JOIN users u ON u.id = o.user_id "
            + "WHERE u.username = 'test.member' AND d.status = 'PAID' AND d.amount_minor = 75000 AND d.campaign_event_id > 0") == 1,
            "the 750 EGP donation is PAID and linked to its campaign");
        r.expect(count("SELECT COUNT(*) FROM payments p JOIN donations d ON d.id = p.donation_id WHERE d.amount_minor = 75000 AND p.method_name = 'CARD' AND p.fee_minor = 2063") >= 1,
            "the payment is saved with the 20.63 EGP card fee");
        GuiRobot.pause(500);
        r.expect(r.pageContainsText("Thank you"), "a thank-you appears in the inbox (Observer)");
        r.snap("home-after-pay");

        r.section("New member: pay later from the profile");
        r.clickNode(cards.get(0));
        r.type("Amount (EGP)", "300");
        r.click("Continue to payment");
        r.click("Cancel");
        r.expectToast("pending", "closing the Pay window keeps the donation pending");
        r.clickTooltip("Profile");
        r.snap("profile-new-member");
        r.expect(r.selectRow("300.00", "PENDING"), "the pending donation is in My Donations");
        r.expect(r.hasButton("Pay") && !r.hasButton("Receipt"), "a pending donation offers Pay, not Receipt");
        r.click("Pay");
        selectRadio("Wallet");
        typePayDetails("0121234");
        r.click("Pay now");
        r.expect(r.modal() != null, "a short wallet number is refused");
        typePayDetails("01012345678");
        r.click("Pay now");
        r.expectToast("Paid 300.00 EGP", "paying a pending donation by wallet");
        r.expect(r.hasButton("Receipt"), "after paying, the same row (still selected) offers Receipt");
        r.click("Receipt");
        r.expect(r.modalTitle() != null && r.modalTitle().startsWith("Receipt"), "the receipt builder opens");
        String receipt = r.previewText();
        r.expect(receipt != null && receipt.contains("300"), "the receipt shows the donation");
        String layers = r.text("receipt-layers");
        r.expect(layers != null && layers.contains("TaxReceiptDecorator") && layers.contains("ThankYouReceiptDecorator"),
            "a user's receipt starts with both layers (Decorator): " + layers);
        untickAll();
        layers = r.text("receipt-layers");
        r.expect(layers != null && !layers.contains("Tax"), "unticking removes the layers: " + layers);
        r.snap("receipt-builder");
        r.closeDialog();
        r.click("Yearly statement");
        String statement = r.previewText();
        r.expect(statement != null && statement.contains("1,050") || statement != null && statement.contains("1050"),
            "the yearly statement adds up 750 + 300 = 1,050 EGP");
        r.expect(("Yearly statement · " + LocalDate.now().getYear()).equals(r.modalTitle()), "the statement window names the year");
        r.snap("yearly-statement");
        r.closeDialog();

        r.section("New member: events");
        r.click("See open events");
        r.expect("Open events".equals(r.modalTitle()), "See open events opens the events list");
        r.snap("events-list");
        long before = count("SELECT COUNT(*) FROM event_registrations er JOIN users u ON u.id = er.user_id WHERE u.username = 'test.member'");
        registerFor("Charity run");
        r.expectToast("Registered for Charity run", "registering for an event");
        r.expect(count("SELECT COUNT(*) FROM event_registrations er JOIN users u ON u.id = er.user_id WHERE u.username = 'test.member'") == before + 1,
            "the registration is saved");
        r.expect(r.pageContainsText("Registered · EVT"), "the list now shows the ticket instead of Register");
        registerFor("Iftar tables");
        r.expectToast("Registered for Iftar", "registering for a second event");
        r.closeDialog();
        r.expect(r.pageContainsText("Charity run for orphans") && r.pageContainsText("Iftar tables"), "My Event Tickets lists both events");

        r.section("New member: volunteering");
        r.clickTooltip("Back to Home");
        cards = r.page().stream().filter(n -> n.getStyleClass().contains("kiosk-card")).toList();
        r.clickNode(cards.get(2));
        r.expect("Become a volunteer".equals(r.modalTitle()), "the Volunteering card opens Become a volunteer");
        r.click("Join as volunteer");
        r.expect(r.fieldMarkedRed() || r.modal() != null, "joining without a skill is refused");
        r.type("Phone", "01055556666");
        r.tick("Skills", "Cooking", "First aid");
        r.tick("Preferred event types (none = any)");
        r.choose("Also volunteer at an event now", "Ramadan");
        r.snap("become-volunteer");
        r.click("Join as volunteer");
        r.expectToast("joined the volunteer team", "becoming a volunteer");
        r.expect(count("SELECT COUNT(*) FROM volunteers v JOIN users u ON u.id = v.user_id WHERE u.username = 'test.member'") == 1, "the volunteer profile is saved and linked to the account");
        r.expect(count("SELECT COUNT(*) FROM volunteer_assignments a JOIN volunteers v ON v.id = a.volunteer_id JOIN users u ON u.id = v.user_id "
            + "JOIN events e ON e.id = a.event_id WHERE u.username = 'test.member' AND e.title LIKE 'Ramadan%'") == 1, "and they help at the Ramadan drive");
        cards = r.page().stream().filter(n -> n.getStyleClass().contains("kiosk-card")).toList();
        r.clickNode(cards.get(2));
        r.expect("My Volunteering".equals(r.modalTitle()), "the Volunteering card now opens My Volunteering");
        r.expect(r.pageContainsText("0 / 20 h"), "the hub shows 0 of 20 hours");
        Button cert = r.button("Get certificate");
        r.expect(cert == null, "Get certificate is locked under 20 hours");
        r.snap("volunteer-hub");
        r.click("Volunteer for an event");
        r.expect("Volunteer for an event".equals(r.modalTitle()), "the hub opens Volunteer for an event");
        r.expect(r.choices("Event").stream().noneMatch(c -> c.contains("Ramadan")), "an event you already help at is not offered again");
        r.choose("Event", "Charity run");
        r.type("Task (optional)", "Water station");
        r.click("Volunteer");
        r.expectToast("volunteering at Charity run", "volunteering for another event");
        GuiRobot.pause(400);
        if ("My Volunteering".equals(r.modalTitle())) {
            r.click("Edit profile");
        }
        r.expect("Edit volunteer profile".equals(r.modalTitle()), "Edit profile opens");
        r.check("Available for events", false);
        r.click("Save changes");
        r.expectToast("Updated your volunteer profile", "editing the volunteer profile");
        r.expect(count("SELECT available FROM volunteers v JOIN users u ON u.id = v.user_id WHERE u.username = 'test.member'") == 0, "availability is saved as off");
        r.closeDialog();

        r.section("New member: inbox, profile, dark mode");
        r.clickTooltip("Profile");
        r.snap("profile-full");
        r.expect(r.pageContainsText("1,050.00 EGP"), "the profile's Total Given is 1,050.00 EGP");
        r.expect(r.pageContainsText("Water station"), "My Volunteering lists the task");
        r.clickTooltip("Inbox");
        r.expect(r.modalTitle() != null && r.modalTitle().startsWith("Inbox"), "on the profile, the bell opens the inbox list");
        r.snap("inbox-popup");
        r.closeDialog();
        r.clickTooltip("Back to Home");
        List<Node> inboxRows = r.page().stream().filter(n -> n.getStyleClass().contains("inbox-row")).toList();
        r.expect(!inboxRows.isEmpty(), "the home inbox lists messages");
        if (!inboxRows.isEmpty()) {
            r.clickNode(inboxRows.get(0));
            r.expect("Message".equals(r.modalTitle()), "clicking a message opens it");
            r.closeDialog();
        }
        r.clickTooltip("Switch to dark mode");
        r.expect(GuiRobot.fx(() -> r.stage.getScene().getRoot().getStyleClass().contains("dark-theme")), "dark mode switches on");
        r.snap("user-home-dark");
        r.clickTooltip("Switch to light mode");
        logout();
    }

    static void existingMember() {
        r.section("Member with history (ahmed.hassan)");
        login("ahmed.hassan", "demo1234");
        r.expect(onUserHome(), "a demo member logs in");
        r.clickTooltip("Profile");
        r.snap("profile-ahmed");
        r.expect(r.rowCount(0) > 0, "Ahmed has donations in his profile");
        Button cert = r.button("Get certificate");
        r.expect(cert != null, "Ahmed has 20+ hours, so Get certificate is open");
        if (cert != null) {
            r.click("Get certificate");
            String text = r.previewText();
            r.expect(text != null && text.contains("Ahmed Hassan") && !text.contains("#"), "the certificate names him (no volunteer id)");
            r.snap("certificate");
            r.closeDialog();
        }
        logout();
    }

    // ---------------------------------------------------------------- admin

    static void admin() {
        login("admin", "admin");
        r.section("Admin: dashboard and reports");
        r.snap("admin-dashboard");
        r.expect(r.pageContainsText("Money raised"), "the dashboard shows Money raised");
        for (String[] rep : new String[][] {{"Donation report", "Donation"}, {"Volunteer report", "Volunteer"}, {"Impact report", "Impact"}}) {
            clickTile(rep[0]);
            r.expect(rep[0].equals(r.modalTitle()), "the " + rep[0] + " opens with its own title");
            String text = r.previewText();
            r.expect(text != null && text.length() > 80, rep[0] + " has content (" + (text == null ? 0 : text.length()) + " chars)");
            r.snap(rep[0].toLowerCase().replace(' ', '-'));
            r.closeDialog();
        }

        donations();
        payments();
        events();
        volunteers();
        beneficiaries();
        users();
        lookups();

        r.section("Admin: audit log");
        r.nav("Audit log");
        r.snap("audit-log");
        r.expect(r.rowCount(0) > 30, "the audit log has many lines: " + r.rowCount(0));
        r.expect(r.rows(0).stream().anyMatch(x -> x.contains("admin")), "the audit log says who did things");
        r.expect(r.rows(0).stream().noneMatch(x -> x.contains("event_types") || x.contains("need_types")), "the audit log names tables in words");
        logout();
    }

    static void donations() {
        r.section("Admin: donors and donations");
        r.nav("Donations");
        r.snap("donations");
        r.expect(r.rowCount(0) >= 25, "the donors table lists the donors: " + r.rowCount(0));
        r.expect(r.rows(1).stream().anyMatch(x -> x.contains("Charity run for orphans")), "the donations table has a Campaign column with campaigns");
        List<String> donationRows = r.rows(1);
        r.expect(!donationRows.isEmpty() && donationRows.get(0).compareTo(donationRows.get(donationRows.size() - 1)) >= 0,
            "donations are listed newest first: " + (donationRows.isEmpty() ? "" : donationRows.get(0).substring(0, 10)));
        List<String> donorRows = r.rows(0);
        r.expect(donorRows.indexOf(donorRows.stream().filter(x -> x.startsWith("ahmed.hassan")).findFirst().orElse("")) < donorRows.indexOf(donorRows.stream().filter(x -> x.startsWith("Cairo Tech")).findFirst().orElse("")),
            "donors are sorted A to Z ignoring case (ahmed.hassan before Cairo Tech Club)");
        r.click("Add donor");
        r.click("Add donor");
        r.expect(r.fieldMarkedRed() || r.modal() != null, "a donor without a name is refused");
        r.type("Name", "Test Donor Co.");
        r.type("Email", "test@donor.local");
        r.click("Add donor");
        r.expectToast("Added donor Test Donor Co.", "adding a donor");
        r.selectRow("Test Donor Co.");
        clickIcon("Edit");
        r.expect("Edit donor".equals(r.modalTitle()), "Edit opens with the donor");
        r.type("Phone", "0225550000");
        r.click("Save changes");
        r.expectToast("Updated donor", "editing a donor");
        r.expect(count("SELECT COUNT(*) FROM donors WHERE name = 'Test Donor Co.' AND phone = '0225550000'") == 1, "the edit is saved");

        r.click("Record check");
        r.expect("Record a check".equals(r.modalTitle()), "Record check opens its own form");
        r.expect(r.choices("Donor").stream().noneMatch(c -> c.contains("#")), "the donor list shows names without ids");
        r.choose("Donor", "Test Donor Co.");
        r.type("Amount (EGP)", "12500");
        r.click("Record check");
        r.expect(r.fieldMarkedRed() || r.modal() != null, "a check without a number is refused");
        r.type("Check number", "CHK-TEST-1");
        r.type("Bank", "CIB");
        r.choose("Campaign", "Ramadan");
        r.snap("record-check");
        r.click("Record check");
        r.expectToast("Recorded a check of 12,500.00 EGP from Test Donor Co.", "recording a check");
        r.expect(count("SELECT COUNT(*) FROM donations WHERE check_number = 'CHK-TEST-1' AND status = 'PAID' AND campaign_event_id > 0") == 1,
            "the check is saved as PAID with its campaign");
        r.expect(r.buttonByTooltip("Undo: record donation") == null && !r.page().stream().anyMatch(n -> n instanceof Button b && b.getTooltip() != null && b.getTooltip().getText().startsWith("Undo")),
            "no undo arrow for a check (it is paid at once)");

        r.click("Record goods");
        r.choose("Donor", "Test Donor Co.");
        r.type("Items", "Winter jackets");
        r.type("Quantity", "0");
        r.type("Estimated value (EGP)", "4000");
        r.click("Record goods");
        r.expect(r.fieldMarkedRed() || r.modal() != null, "a quantity of 0 is refused");
        r.type("Quantity", "40");
        r.click("Record goods");
        r.expectToast("40 x Winter jackets (worth 4,000.00 EGP)", "recording goods");

        r.expect(r.selectRow("Test Donor Co.", "Winter jackets"), "the goods appear in the donations table");
        r.expect(r.hasButton("Receipt") && !r.hasButton("Cancel donation"), "a paid donation offers Receipt only");
        r.click("Receipt");
        r.expect(r.text("receipt-layers") != null && r.text("receipt-layers").contains("BasicReceipt"), "an admin receipt starts as a basic receipt");
        tickAll();
        r.expect(r.text("receipt-layers").contains("TaxReceiptDecorator"), "ticking the tax part adds a layer");
        r.closeDialog();

        r.expect(r.selectRow("PENDING"), "a pending online donation is listed");
        r.expect(r.hasButton("Cancel donation") && !r.hasButton("Receipt"), "a pending donation offers Cancel donation only");
        r.click("Cancel donation");
        r.expect("Cancel donation".equals(r.modalTitle()) && r.hasButton("Go back"), "cancelling asks first, with Go back");
        r.snap("cancel-dialog");
        long pending = count("SELECT COUNT(*) FROM donations WHERE status = 'PENDING'");
        r.click("Go back");
        r.expect(count("SELECT COUNT(*) FROM donations WHERE status = 'PENDING'") == pending, "Go back leaves the donation alone");
        r.click("Cancel donation");
        r.click("Cancel donation");
        r.expectToast("Cancelled the donation", "cancelling a pending donation");
        r.expect(count("SELECT COUNT(*) FROM donations WHERE status = 'PENDING'") == pending - 1, "the donation is saved as cancelled");

        r.selectRow("Test Donor Co.");
        r.click("Yearly statement");
        String st = r.previewText();
        r.expect(st != null && st.contains("Test Donor Co."), "a donor's yearly statement opens");
        r.closeDialog();
        r.selectRow("Test Donor Co.");
        clickIcon("Delete");
        r.click("Delete");
        GuiRobot.pause(300);
        List<String> t = r.newToasts();
        r.expect(t.stream().anyMatch(x -> x.startsWith("ERROR")), "a donor with donations cannot be deleted: " + t);
        r.click("Add donor");
        r.type("Name", "Temporary Donor");
        r.click("Add donor");
        r.selectRow("Temporary Donor");
        clickIcon("Delete");
        r.click("Delete");
        r.expectToast("Deleted donor Temporary Donor", "deleting a donor without donations");
    }

    static void payments() {
        r.section("Admin: payments");
        r.nav("Payments");
        r.snap("payments");
        r.expect(r.rowCount(0) >= 45, "the payments table lists the online payments: " + r.rowCount(0));
        r.expect(r.rows(0).stream().anyMatch(x -> x.contains("FAILED")), "the declined payment is listed as failed");
        r.expect(r.pageContainsText("Paid online") && r.pageContainsText("Gateway fees"), "the payment totals are shown");
    }

    static void events() {
        r.section("Admin: events and their life (State)");
        r.nav("Events");
        r.snap("events");
        r.click("New event");
        r.type("Title", "Test food drive");
        r.type("Date", LocalDate.now().minusDays(1).toString());
        r.type("Capacity", "2");
        r.click("Create event");
        r.expect(r.formError() != null, "a date in the past is refused inside the form: " + r.formError());
        r.type("Date", LocalDate.now().plusDays(3).toString());
        r.type("Location", "Test branch");
        r.choose("Event type", "Outreach");
        r.click("Create event");
        r.expectToast("Created event Test food drive", "creating an event");
        r.selectRow("Test food drive");
        r.expect(r.hasButton("Open registration") && !r.hasButton("Start event") && !r.hasButton("Send reminder"),
            "a planned event offers Open registration (no Start, no reminder)");
        r.expect(r.pageContainsText("is planned"), "the lifecycle box shows the event's state");
        clickIcon("Edit");
        r.type("Capacity", "3");
        r.click("Save changes");
        r.expectToast("Updated event Test food drive", "editing an event");
        r.selectRow("Test food drive");
        r.click("Open registration");
        r.expectToast("Opened registration for Test food drive", "opening registration");
        r.selectRow("Test food drive");
        r.expect(r.hasButton("Start event") && r.hasButton("Send reminder") && !r.hasButton("Open registration"), "an open event offers Start and Send reminder");
        r.click("Send reminder");
        r.expectToast("Sent a reminder", "sending a reminder");
        r.snap("event-open");

        // a busy open event: registrations listed by name, the volunteers table filled
        r.selectRow("Ramadan food-box drive");
        r.expect(r.pageContainsText("Registrations · Ramadan food-box drive"), "the registrations section names the selected event");
        r.expect(r.rowCount(1) >= 9, "the Ramadan drive lists its registrations: " + r.rowCount(1));
        r.expect(r.rowCount(2) >= 1, "and its volunteers: " + r.rowCount(2));
        r.snap("event-registrations");

        // ongoing: attendance
        r.selectRow("First-aid workshop");
        r.expect(r.hasButton("Complete event") && !r.hasButton("Start event"), "an ongoing event offers Complete");
        List<String> regs = r.rows(1);
        String notYet = regs.stream().filter(x -> x.contains("No")).findFirst().orElse(null);
        r.expect(notYet != null, "the workshop has people not yet marked as attended");
        if (notYet != null) {
            String ticket = notYet.split(" \\| ")[0];
            r.selectRow(ticket);
            r.click("Mark attended");
            r.expectToast("as attended", "marking attendance");
            r.expect(count("SELECT attended FROM event_registrations WHERE ticket_code = ?", ticket) == 1, "attendance is saved");
        }

        // completed: nothing to change
        r.selectRow("Winter blankets drive");
        r.expect(!r.hasButton("Start event") && !r.hasButton("Complete event") && !r.hasButton("Send reminder") && !r.hasButton("Open registration"),
            "a completed event offers no lifecycle buttons");

        // start and complete the test event (with confirmations)
        r.selectRow("Test food drive");
        r.click("Start event");
        r.expect("Start event".equals(r.modalTitle()), "Start asks first");
        r.click("Start event");
        r.expectToast("Started Test food drive", "starting an event");
        r.selectRow("Test food drive");
        r.click("Complete event");
        r.click("Complete event");
        r.expectToast("Completed Test food drive", "completing an event");
        r.expect(count("SELECT COUNT(*) FROM events WHERE title = 'Test food drive' AND status = 'COMPLETED'") == 1, "the event is saved as completed");

        // delete a planned one
        r.selectRow("Clothes sorting day");
        clickIcon("Delete");
        r.expect("Delete event".equals(r.modalTitle()), "Delete asks first");
        r.click("Delete");
        r.expectToast("Deleted Clothes sorting day", "deleting a planned event");
    }

    static void volunteers() {
        r.section("Admin: volunteers (Command undo, hours, certificate)");
        r.nav("Volunteers");
        r.snap("volunteers");
        r.click("Add volunteer");
        r.type("Name", "Test Volunteer");
        r.click("Add volunteer");
        r.expect(r.modal() != null, "a volunteer without a skill is refused");
        r.tick("Skills", "Driving");
        r.click("Add volunteer");
        r.expectToast("Added volunteer Test Volunteer", "adding a volunteer");

        r.selectRow("Test Volunteer");
        r.click("Assign to event");
        r.expect(r.choices("Event").stream().noneMatch(c -> c.contains("Winter blankets")), "completed events are not offered for assigning");
        r.choose("Event", "Iftar tables");
        r.type("Task (optional)", "Driving the van");
        r.click("Assign");
        r.expectToast("Assigned Test Volunteer to Iftar tables", "assigning a volunteer");
        boolean arrow = r.page().stream().anyMatch(n -> n instanceof Button b && b.getTooltip() != null && b.getTooltip().getText().startsWith("Undo"));
        r.expect(arrow, "the undo arrow appears after assigning (Command)");
        Button undo = (Button) r.page().stream().filter(n -> n instanceof Button b && b.getTooltip() != null && b.getTooltip().getText().startsWith("Undo")).findFirst().orElse(null);
        if (undo != null) {
            Platform.runLater(undo::fire);
            GuiRobot.pause(700);
            r.expectToast("Undone", "undoing the assignment");
            r.expect(count("SELECT COUNT(*) FROM volunteer_assignments a JOIN volunteers v ON v.id = a.volunteer_id WHERE v.name = 'Test Volunteer'") == 0,
                "the assignment is removed");
        }
        r.selectRow("Test Volunteer");
        r.click("Assign to event");
        r.choose("Event", "First-aid workshop");
        r.click("Assign");
        r.expectToast("Assigned Test Volunteer", "assigning to the event happening today");
        r.selectRow("Test Volunteer");
        r.expect(r.pageContainsText("Events · Test Volunteer"), "the detail section names the volunteer");
        r.selectRow("First-aid workshop", "General help");
        r.expect(r.hasButton("Add hours"), "Add hours is offered for an event that has started");
        r.click("Add hours");
        r.type("Hours to add (0 logged so far)", "2.5");
        r.click("Add hours");
        r.expect(r.fieldMarkedRed(), "2.5 hours is refused (whole hours)");
        r.type("Hours to add (0 logged so far)", "21");
        r.click("Add hours");
        r.expectToast("Added 21 hour(s)", "adding hours");
        r.selectRow("Test Volunteer");
        r.expect(r.hasButton("Certificate"), "21 hours unlocks the certificate");
        r.click("Certificate");
        r.expect(r.modalTitle() != null && r.modalTitle().contains("Test Volunteer"), "the certificate opens with the volunteer's name");
        r.closeDialog();
        r.selectRow("Test Volunteer");
        clickIcon("Delete");
        r.click("Delete");
        GuiRobot.pause(300);
        List<String> t = r.newToasts();
        r.expect(t.stream().anyMatch(x -> x.startsWith("ERROR")), "a volunteer with hours cannot be deleted: " + t);

        r.selectRow("Khaled Omran");
        r.click("Assign to event");
        r.choose("Event", "Charity run");
        r.click("Assign");
        r.expect(r.formError() != null, "an unavailable volunteer cannot be assigned: " + r.formError());
        r.closeDialog();

        r.selectRow("Mariam Adel");
        clickIcon("Edit");
        r.tick("Preferred event types (none = any)", "Workshop");
        r.click("Save changes");
        r.expectToast("Updated volunteer Mariam Adel", "editing a volunteer");
        r.selectRow("Mariam Adel");
        r.click("Assign to event");
        r.choose("Event", "Charity run");
        r.click("Assign");
        r.expect(r.formError() != null, "a volunteer who only likes workshops is not assigned to a fundraiser: " + r.formError());
        r.closeDialog();
    }

    static void beneficiaries() {
        r.section("Admin: beneficiaries (30-day rule, Strategy, impact)");
        r.nav("Beneficiaries");
        r.snap("beneficiaries");
        r.click("Add beneficiary");
        r.type("Name", "Test family");
        r.type("Family size", "5");
        r.choose("Need", "Shelter");
        r.type("Need level (1 low – 5 urgent)", "9");
        r.click("Add beneficiary");
        r.expect(r.fieldMarkedRed(), "a need level of 9 is refused");
        r.type("Need level (1 low – 5 urgent)", "4");
        r.click("Add beneficiary");
        r.expectToast("Added beneficiary Test family", "adding a beneficiary");

        r.selectRow("Test family");
        r.expect(r.pageContainsText("Aid history · Test family"), "the aid history names the family");
        r.click("Give aid");
        r.choose("Aid type", "Shelter");
        r.type("Quantity", "1");
        r.click("Give aid");
        r.expectToast("Gave 1 Shelter to Test family", "giving aid");
        r.selectRow("Test family");
        r.click("Give aid");
        r.choose("Aid type", "Shelter");
        r.click("Give aid");
        r.expect(r.formError() != null && r.formError().contains("30 days"), "the same aid within 30 days is refused: " + r.formError());
        r.closeDialog();
        Button undo = (Button) r.page().stream().filter(n -> n instanceof Button b && b.getTooltip() != null && b.getTooltip().getText().startsWith("Undo")).findFirst().orElse(null);
        r.expect(undo != null, "giving aid can be undone");
        if (undo != null) {
            Platform.runLater(undo::fire);
            GuiRobot.pause(700);
            r.expectToast("Undone", "undoing the aid");
        }

        // distribute with each policy: Shelter families (the test family + the demo ones)
        r.click("Distribute aid");
        r.expect("Distribute aid".equals(r.modalTitle()), "Distribute aid opens");
        r.expect(r.choices("How to share them (families get aid once every 30 days)").size() == 3, "three sharing policies are offered");
        r.choose("Aid type", "Shelter");
        r.type("Units available", "20");
        r.choose("How to share them (families get aid once every 30 days)", "By need");
        r.snap("distribute");
        r.click("Distribute");
        r.expectToast("Distributed 20 Shelter", "distributing aid by need");
        r.click("Distribute aid");
        r.choose("Aid type", "Shelter");
        r.type("Units available", "5");
        r.click("Distribute");
        r.expect(r.formError() != null, "distributing again within 30 days finds nobody: " + r.formError());
        r.closeDialog();

        r.click("Add impact note");
        r.type("Program", "Shelter repairs");
        r.type("What changed for the families?", "Two roofs fixed before the rain.");
        r.type("Rating (1 low – 5 high)", "5");
        r.click("Save note");
        r.expectToast("Saved an impact note for Shelter repairs", "adding an impact note");
        r.click("Impact report");
        String rep = r.previewText();
        r.expect(rep != null && rep.contains("Shelter"), "the impact report includes the new aid");
        r.closeDialog();

        r.selectRow("Test family");
        clickIcon("Delete");
        r.click("Delete");
        GuiRobot.pause(300);
        List<String> t = r.newToasts();
        r.expect(t.stream().anyMatch(x -> x.startsWith("ERROR")), "a family with aid history cannot be deleted: " + t);
    }

    static void users() {
        r.section("Admin: users, roles and messages (Proxy, Strategy)");
        r.nav("Users & messages");
        r.snap("users");
        r.selectRow("test.member");
        r.expect(r.hasButton("Make admin") && !r.hasButton("Make user"), "a USER row offers Make admin");
        r.click("Make admin");
        r.expect("Change role".equals(r.modalTitle()), "changing a role asks first");
        r.click("Make admin");
        r.expectToast("test.member is now an admin", "making a user an admin");
        r.selectRow("test.member");
        r.click("Make user");
        r.click("Make user");
        r.expectToast("test.member is now a user", "making them a user again");
        r.expect(count("SELECT COUNT(*) FROM users WHERE username = 'test.member' AND role = 'USER'") == 1, "the role is saved");

        r.selectRow("admin@resala.local");
        r.click("Make user");
        r.click("Make user");
        GuiRobot.pause(300);
        List<String> t = r.newToasts();
        r.expect(t.stream().anyMatch(x -> x.startsWith("ERROR")), "an admin cannot remove their own admin role: " + t);

        r.selectRow("test.member");
        r.click("Disable");
        r.expect("Disable account".equals(r.modalTitle()), "disabling asks first");
        r.click("Disable");
        r.expectToast("Disabled test.member", "disabling an account");
        r.selectRow("test.member");
        r.expect(r.hasButton("Enable"), "a disabled account offers Enable");
        r.click("Enable");
        r.expectToast("Enabled test.member", "enabling it again");

        for (String channel : List.of("SMS", "SOCIAL", "EMAIL")) {
            setChannel(channel);
            r.expectToast("Messages now go out by " + channel, "switching the channel to " + channel);
            r.selectRow("test.member");
            r.click("Send message");
            r.click("Send");
            r.expect(r.modal() != null && r.fieldMarkedRed(), "an empty message is refused");
            r.type("Message", "Hello from the robot by " + channel);
            r.click("Send");
            GuiRobot.pause(600);
            r.expect(count("SELECT COUNT(*) FROM messages m JOIN users u ON u.id = m.user_id WHERE u.username = 'test.member' AND m.channel = ? AND m.text LIKE 'Hello from the robot%'", channel) == 1,
                "the " + channel + " message is saved in the member's inbox");
            r.newToasts();
        }
    }

    static void lookups() {
        r.section("Admin: lookup tables");
        r.nav("Lookup tables");
        r.snap("lookups");
        r.click("Add event type");
        r.type("Name", "Workshop");
        r.click("Add");
        r.expect(r.formError() != null, "a duplicate name is refused inside the form: " + r.formError());
        r.type("Name", "Blood drive");
        r.click("Add");
        r.expectToast("Added event type Blood drive", "adding an event type");
        r.selectRow("Blood drive");
        r.click("Rename");
        r.type("New name", "Blood donation day");
        r.click("Rename");
        r.expectToast("Renamed event type Blood drive to Blood donation day", "renaming");
        r.selectRow("Blood donation day");
        clickIcon("Delete");
        r.click("Delete");
        r.expectToast("Deleted event type Blood donation day", "deleting an unused lookup");
        switchLookup("Skills");
        r.expect(r.rows(0).stream().anyMatch(x -> x.contains("Cooking")), "switching to Skills shows the skills");
        r.expect(r.hasButton("Add skill"), "the add button follows the table (Add skill)");
        switchLookup("Need types");
        r.expect(r.rows(0).stream().anyMatch(x -> x.contains("Shelter")), "switching to Need types shows the needs");
    }

    static void memberSeesTheResults() {
        r.section("The member sees what the staff did (Observer)");
        login("test.member", "test1234");
        r.expect(onUserHome(), "test.member still logs in after disable/enable");
        r.expect(r.pageContainsText("Hello from the robot by SMS"), "the SMS message is in the inbox");
        r.expect(r.pageContainsText("Hello from the robot by EMAIL"), "the email message is in the inbox");
        r.snap("member-inbox-after");
        logout();
        r.section("Narrow window (960 x 600)");
        GuiRobot.fxDo(() -> { r.stage.setWidth(960); r.stage.setHeight(600); });
        login("admin", "admin");
        for (String p : List.of("Dashboard", "Donations", "Payments", "Events", "Volunteers", "Beneficiaries", "Users & messages", "Lookup tables", "Audit log")) {
            r.nav(p);
            r.snap("narrow-" + p.toLowerCase().replace(" & ", "-").replace(' ', '-'));
        }
        r.pass("all admin pages photographed at 960 x 600");
        logout();
    }

    // ---------------------------------------------------------------- small helpers

    static void selectRadio(String text) {
        Node m = r.modal();
        GuiRobot.fxDo(() -> {
            for (Node n : GuiRobot.all(m, new java.util.ArrayList<>())) if (n instanceof RadioButton rb && rb.getText().contains(text)) rb.fire();
        });
        GuiRobot.pause(400);
    }

    static void typePayDetails(String text) {
        Node m = r.modal();
        GuiRobot.fxDo(() -> {
            for (Node n : GuiRobot.all(m, new java.util.ArrayList<>())) if (n instanceof TextField t && GuiRobot.shown(t)) t.setText(text);
        });
        GuiRobot.pause(300);
    }

    static void registerFor(String title) {
        Node m = r.modal();
        Button b = GuiRobot.fx(() -> {
            for (Node n : GuiRobot.all(m, new java.util.ArrayList<>())) {
                if (n instanceof javafx.scene.layout.HBox row && row.getStyleClass().contains("inbox-row")) {
                    boolean match = false;
                    Button reg = null;
                    for (Node c : GuiRobot.all(row, new java.util.ArrayList<>())) {
                        if (c instanceof Label l && l.getText() != null && l.getText().contains(title)) match = true;
                        if (c instanceof Button x && "Register".equals(x.getText())) reg = x;
                    }
                    if (match) return reg;
                }
            }
            return null;
        });
        if (b == null) { r.fail("no Register button for " + title); return; }
        Platform.runLater(b::fire);
        GuiRobot.pause(900);
    }

    static void untickAll() {
        Node m = r.modal();
        GuiRobot.fxDo(() -> { for (Node n : GuiRobot.all(m, new java.util.ArrayList<>())) if (n instanceof CheckBox c && c.isSelected()) c.fire(); });
        GuiRobot.pause(300);
    }

    static void tickAll() {
        Node m = r.modal();
        GuiRobot.fxDo(() -> { for (Node n : GuiRobot.all(m, new java.util.ArrayList<>())) if (n instanceof CheckBox c && !c.isSelected()) c.fire(); });
        GuiRobot.pause(300);
    }

    /** Icon buttons (Edit, Delete) have no text, only a tooltip; this finds the one above the selected table. */
    static void clickIcon(String tooltip) {
        r.clickTooltip(tooltip);
    }

    static void clickTile(String title) {
        for (Node n : r.page()) {
            if (n.getStyleClass().contains("action-tile")) {
                boolean match = GuiRobot.fx(() -> GuiRobot.all(n, new java.util.ArrayList<>()).stream().anyMatch(c -> c instanceof Label l && title.equals(l.getText())));
                if (match) { r.clickNode(n); return; }
            }
        }
        r.fail("tile " + title + " not found");
    }

    static void setChannel(String channel) {
        for (Node n : r.page()) {
            if (n instanceof ComboBox<?> cb && cb.getItems().contains("EMAIL")) {
                @SuppressWarnings("unchecked") ComboBox<String> c = (ComboBox<String>) cb;
                Platform.runLater(() -> c.setValue(channel));
                GuiRobot.pause(600);
                return;
            }
        }
        r.fail("channel drop-down not found");
    }

    static void switchLookup(String name) {
        for (Node n : r.page()) {
            if (n instanceof ComboBox<?> cb && cb.getItems().contains("Skills")) {
                @SuppressWarnings("unchecked") ComboBox<String> c = (ComboBox<String>) cb;
                Platform.runLater(() -> c.setValue(name));
                GuiRobot.pause(700);
                return;
            }
        }
        r.fail("lookup table drop-down not found");
    }
}
