package com.resala;

import com.resala.admin.ActivityLog;
import com.resala.admin.NeedType;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationStatus;
import com.resala.donation.DonationType;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.controller.AppController;
import com.resala.gui.ModelObserver;
import com.resala.notification.Message;
import com.resala.payment.Payment;
import com.resala.report.Report;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

// tests full stories, the same way the gui does it
class StoryTest {

    private AppController app;
    private final AtomicInteger viewRefreshes = new AtomicInteger();

    @BeforeEach
    void setUp() {
        app = new AppController(TestDb.fresh());
        ModelObserver view = viewRefreshes::incrementAndGet;
        app.registerObserver(view);
    }

    @Test
    void storyA_donorGives500OnlineByCard() {
        app.account().login("user", "user");
        Donor me = app.donations().myDonor();
        Donation donation = app.donations().donate(DonationType.ONLINE,
            new DonationRequest(me.getId(), 500, 0, null, null, null, 0));
        assertEquals(DonationStatus.PENDING, donation.getStatus());

        assertThrows(IllegalArgumentException.class,
            () -> app.donations().pay(donation.getId(), "CARD", "123"));
        Payment p = app.donations().pay(donation.getId(), "CARD", "4111111111111111");
        assertTrue(p.isPaid());
        assertEquals(13.75, p.getFee(), 1e-9);
        assertEquals(DonationStatus.PAID, app.donations().myDonations().get(0).getStatus());

        String receipt = app.donations().receipt(donation.getId(), true, true);
        assertTrue(receipt.contains("Tax section") && receipt.contains("Thank you"));
        List<Message> inbox = app.account().inbox();
        assertTrue(inbox.get(0).text().startsWith("Thank you"));
        String statement = app.donations().yearlyStatement(me.getId(), LocalDate.now().getYear());
        assertTrue(statement.endsWith("Total: 500.00 EGP"));
        assertTrue(viewRefreshes.get() >= 3, "the views were told about each change (MVC Observer)");
    }

    @Test
    void storyB_anEventChangesDate() {
        app.account().login("admin", "admin");
        Event event = app.events().createEvent(
            new EventRequest("Ramadan food boxes", LocalDate.now().plusDays(5), "Giza", 30, 0));
        assertEquals("PLANNED", event.getStatus());
        app.events().openEvent(event.getId());
        app.account().logout();

        app.account().login("user", "user");
        EventRegistration ticket = app.events().registerForEvent(event.getId());
        assertNotNull(ticket.ticketCode());
        app.account().logout();

        app.account().login("admin", "admin");
        app.events().updateEvent(event.getId(),
            new EventRequest(event.getTitle(), LocalDate.now().plusDays(6), "Giza", 30, 0));
        List<ActivityLog> log = app.admin().activityLog();
        assertTrue(log.stream().anyMatch(a -> a.action().contains("date changed")));
        app.events().startEvent(event.getId());
        app.events().markAttended(ticket.id());
        app.events().completeEvent(event.getId());
        assertThrows(RuntimeException.class, () -> app.events().openEvent(event.getId()));
        app.account().logout();

        app.account().login("user", "user");
        List<Message> inbox = app.account().inbox();
        assertTrue(inbox.stream().anyMatch(m -> m.text().contains("date changed")));
    }

    @Test
    void storyC_adminWorksThenUndoes() {
        app.account().login("user", "user");
        assertThrows(IllegalStateException.class, () -> app.admin().addLookup("skills", "Driving"));
        app.account().logout();

        app.account().login("admin", "admin");
        app.admin().addLookup("skills", "Driving");
        assertTrue(app.volunteers().skills().stream().anyMatch(s -> s.name().equals("Driving")));

        NeedType food = app.beneficiaries().needTypes().stream().filter(n -> n.name().equals("Food")).findFirst().orElseThrow();
        Beneficiary family = app.beneficiaries().addBeneficiary(
            new Beneficiary(0, "Hassan family", 5, food, 4, LocalDate.now()));
        app.beneficiaries().giveAid(family.getId(), "Food", 2);
        assertEquals(1, app.beneficiaries().aidHistory(family.getId()).size());
        assertEquals("give 2 Food to beneficiary #" + family.getId(), app.beneficiaries().nextAidUndo());
        app.beneficiaries().undoAid();
        assertEquals(0, app.beneficiaries().aidHistory(family.getId()).size());

        for (Report report : List.of(app.reports().donationReport(), app.reports().volunteerReport(), app.reports().impactReport())) {
            String text = report.getText();
            assertTrue(text.startsWith("RESALA CHARITY") && text.endsWith("-- end of report --"));
        }
        app.admin().setChannel("SMS");
        long userId = app.admin().users().stream().filter(u -> u.getUsername().equals("user")).findFirst().orElseThrow().getId();
        app.admin().sendMessage(userId, "Your food box is ready");
        app.account().logout();
        app.account().login("user", "user");
        List<Message> inbox = app.account().inbox();
        assertEquals("SMS", inbox.get(0).channel());
    }
}
