package com.resala.gui;

import com.resala.TestDb;
import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRequest;
import com.resala.facade.ResalaFacade;
import com.resala.payment.CardPaymentMethod;
import com.resala.volunteer.Volunteer;
import javafx.application.Platform;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import java.io.File;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Manual GUI check (not a unit test): starts the real window on an in-memory database with demo data,
 * logs in as admin and as a user, opens every screen and saves a PNG of each to target/gui-snapshots.
 * Run:  xvfb-run -a mvn -q exec:java -Dexec.classpathScope=test -Dexec.mainClass=com.resala.gui.GuiSnapshots
 */
public class GuiSnapshots {

    public static void main(String[] args) throws Exception {
        File out = new File("target/gui-snapshots");
        out.mkdirs();
        Platform.startup(() -> {
            try {
                run(out);
            } catch (Throwable t) {
                t.printStackTrace();
                DONE.countDown();
            }
        });
        DONE.await();
        Platform.exit();
        System.exit(0);
    }

    private static void run(File out) throws Exception {
        Connection conn = TestDb.fresh();
        ResalaFacade facade = new ResalaFacade(conn);
        seed(facade, conn);

        Stage stage = new Stage();
        stage.setResizable(false);
        MainWindow window = new MainWindow(stage, new AppController(facade));
        facade.registerObserver(window);
        window.showLogin();
        stage.show();

        // Each step runs, then the app gets a moment to render (like a real click) before the snapshot.
        List<Object[]> steps = new java.util.ArrayList<>();
        steps.add(new Object[]{"00-login-signin", (Runnable) () -> {}});
        steps.add(new Object[]{"01-login-signup", (Runnable) () -> window.showSignUpTab()});
        steps.add(new Object[]{"10-admin-dashboard", (Runnable) () -> check(window.login("admin", "admin"), "admin login")});
        steps.add(new Object[]{"11-admin-donations", (Runnable) () -> window.adminView().manageDonations()});
        steps.add(new Object[]{"11c-admin-donations-selected", (Runnable) () -> window.adminView().selectFirstDonation()});
        steps.add(new Object[]{"11d-admin-donations-search", (Runnable) () -> typeInSearch(stage, "nile")});
        steps.add(new Object[]{"11b-admin-payments", (Runnable) () -> window.adminView().managePayments()});
        steps.add(new Object[]{"12-admin-events", (Runnable) () -> window.adminView().manageEvents()});
        steps.add(new Object[]{"12b-admin-events-selected", (Runnable) () -> selectFirstRow(stage)});
        steps.add(new Object[]{"13-admin-volunteers", (Runnable) () -> window.adminView().manageVolunteers()});
        steps.add(new Object[]{"14-admin-beneficiaries", (Runnable) () -> window.adminView().manageBeneficiaries()});
        steps.add(new Object[]{"15-admin-users", (Runnable) () -> window.adminView().showUsers()});
        steps.add(new Object[]{"16-admin-lookups", (Runnable) () -> window.adminView().showLookups()});
        steps.add(new Object[]{"17-admin-audit", (Runnable) () -> window.adminView().showAuditLog()});
        steps.add(new Object[]{"18-admin-xray", (Runnable) () -> {
            window.adminView().manageDonations();
            window.ui().toggleXray();
            long donorId = facade.listDonors().get(0).getId();
            window.ui().ask("donate", "type", "CHECK", "donorId", donorId, "amount", "750",
                "checkNumber", "CHK-9001", "bankName", "Banque Misr");
        }});
        steps.add(new Object[]{"18b-admin-xray-closed", (Runnable) () -> window.ui().toggleXray()});
        steps.add(new Object[]{"20-user-home", (Runnable) () -> {
            facade.logout();
            window.showLogin();
            check(window.login("user", "user"), "user login");
        }});
        steps.add(new Object[]{"21-user-profile", (Runnable) () -> window.portal().showProfile()});
        steps.add(new Object[]{"30-dark-user-home", (Runnable) () -> {
            window.toggleTheme();
            window.portal().showHome();
        }});
        steps.add(new Object[]{"31-dark-user-profile", (Runnable) () -> window.portal().showProfile()});
        steps.add(new Object[]{"32-dark-admin-donations", (Runnable) () -> {
            facade.logout();
            window.showLogin();
            check(window.login("admin", "admin"), "admin login");
            window.adminView().manageDonations();
        }});
        steps.add(new Object[]{"33-dark-admin-dashboard", (Runnable) () -> window.adminView().showDashboard()});
        steps.add(new Object[]{"34-dark-admin-beneficiaries", (Runnable) () -> window.adminView().manageBeneficiaries()});
        runSteps(stage, out, steps, 0);
    }

    private static void runSteps(Stage stage, File out, List<Object[]> steps, int i) {
        if (i == steps.size()) {
            System.out.println("Snapshots written to " + out.getAbsolutePath());
            DONE.countDown();
            return;
        }
        ((Runnable) steps.get(i)[1]).run();
        javafx.animation.PauseTransition pause = new javafx.animation.PauseTransition(javafx.util.Duration.millis(700));
        pause.setOnFinished(e -> {
            try {
                snap(stage, out, (String) steps.get(i)[0]);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            runSteps(stage, out, steps, i + 1);
        });
        pause.play();
    }

    private static final CountDownLatch DONE = new CountDownLatch(1);

    /** Demo data entered through the facade, the same way the screens do it. */
    private static void seed(ResalaFacade f, Connection conn) {
        f.login("user", "user");
        Donor me = f.myDonor();
        Donation online = f.donate("ONLINE", DonationRequest.online(me.getId(), 500));
        f.payDonation(online.getId(), new CardPaymentMethod(), "4111 1111 1111 1111");
        f.donate("ONLINE", DonationRequest.online(me.getId(), 250));
        f.logout();

        f.login("admin", "admin");
        Donor company = f.addDonor(new Donor(0, 0, "Nile Foods Co.", "csr@nilefoods.example", "0223456789"));
        f.donate("CHECK", DonationRequest.check(company.getId(), 20000, "CHK-7781", "National Bank of Egypt"));
        f.donate("IN_KIND", DonationRequest.inKind(company.getId(), 3500, "Food boxes", 70));
        List<EventType> types = f.eventTypes();
        Event drive = f.createEvent(new EventRequest("Ramadan food-box drive", LocalDate.now().plusDays(10), "Dokki branch", 60, types.get(2).id()));
        f.openEvent(drive.getId());
        Event workshop = f.createEvent(new EventRequest("First-aid workshop", LocalDate.now().plusDays(3), "Maadi branch", 25, types.get(2 - 1).id()));
        f.openEvent(workshop.getId());
        f.startEvent(workshop.getId());
        List<Skill> skills = f.skills();
        Volunteer v = new Volunteer(0, 0, "Mariam Adel", "01012345678", true);
        v.setSkills(List.of(skills.get(0)));
        v = f.addVolunteer(v);
        f.logHours(f.assignVolunteer(v.getId(), workshop.getId(), "First-aid station").id(), 22);
        List<NeedType> needs = f.needTypes();
        NeedType food = needs.stream().filter(n -> n.name().equals("Food")).findFirst().orElseThrow();
        f.addBeneficiary(new Beneficiary(0, "Abdelrahman family", 6, food, 5, LocalDate.now().minusDays(40)));
        f.addBeneficiary(new Beneficiary(0, "Samir family", 3, food, 3, LocalDate.now().minusDays(20)));
        f.distribute("Food", 9);
        f.addImpactNote("Food boxes", "Families report fewer skipped meals this month", 4);
        f.logout();

        f.login("user", "user");
        f.registerForEvent(drive.getId());
        Volunteer mine = f.becomeVolunteer("Demo User", "01111111111", List.of(skills.get(1)), List.of());
        f.logout();
        f.login("admin", "admin");
        f.assignVolunteer(mine.getId(), drive.getId(), "Packing boxes");
        f.sendReminder(drive.getId());
        f.logout();
    }

    private static void snap(Stage stage, File dir, String name) throws Exception {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        WritableImage image = stage.getScene().snapshot(null);
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        java.awt.image.BufferedImage png = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        javafx.scene.image.PixelReader pixels = image.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                png.setRGB(x, y, pixels.getArgb(x, y));
            }
        }
        javax.imageio.ImageIO.write(png, "png", new File(dir, name + ".png"));
    }

    /** Types into the page's search box, like a user would. */
    private static void typeInSearch(Stage stage, String text) {
        stage.getScene().getRoot().applyCss();
        for (javafx.scene.Node node : stage.getScene().getRoot().lookupAll(".header-search")) {
            if (node instanceof javafx.scene.control.TextField field) {
                field.setText(text);
            }
        }
    }

    /** Selects the first row of the first table on the screen, like a click. */
    private static void selectFirstRow(Stage stage) {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        for (javafx.scene.Node node : stage.getScene().getRoot().lookupAll(".table-view")) {
            if (node instanceof javafx.scene.control.TableView<?> table && !table.getItems().isEmpty()) {
                table.getSelectionModel().select(0);
                return;
            }
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new IllegalStateException(what + " failed");
        }
    }
}
