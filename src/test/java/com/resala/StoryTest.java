package com.resala;

import com.resala.admin.AuditLog;
import com.resala.admin.NeedType;
import com.resala.auth.AuthException;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.DonationStatus;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.facade.ResalaFacade;
import com.resala.gui.AppController;
import com.resala.gui.Controller;
import com.resala.gui.ModelObserver;
import com.resala.notification.Message;
import com.resala.payment.Payment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The three stories from the reading guide, run end to end through the real Controller and Facade
 * (the same path the screens use), on a fresh database.
 */
class StoryTest {

    private ResalaFacade facade;
    private Controller controller;
    private final AtomicInteger viewRefreshes = new AtomicInteger();

    @BeforeEach
    void setUp() {
        facade = new ResalaFacade(TestDb.fresh());
        controller = new AppController(facade);
        ModelObserver view = viewRefreshes::incrementAndGet;
        facade.registerObserver(view);
    }

    @SuppressWarnings("unchecked")
    private <T> T call(String action, Object... kv) {
        Map<String, Object> in = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            in.put((String) kv[i], kv[i + 1]);
        }
        return (T) controller.handle(action, in);
    }

    @Test
    void storyA_donorGives500OnlineByCard() {
        call("login", "username", "user", "password", "user");
        Donor me = call("myDonor");
        Donation donation = call("donate", "type", "ONLINE", "donorId", me.getId(), "amount", "500"); // Factory Method
        assertEquals(DonationStatus.PENDING, donation.getStatus());

        assertThrows(IllegalArgumentException.class,
            () -> call("pay", "donationId", donation.getId(), "method", "CARD", "details", "123"));      // Strategy validate
        Payment p = call("pay", "donationId", donation.getId(), "method", "CARD", "details", "4111111111111111");
        assertTrue(p.isPaid());                                                                        // Adapter -> provider
        assertEquals(13.75, p.getFee(), 1e-9);                                                         // card fee 2.75%
        assertEquals(DonationStatus.PAID, facade.myDonations().get(0).getStatus());

        String receipt = call("receipt", "donationId", donation.getId(), "tax", true, "thanks", true);  // Decorator
        assertTrue(receipt.contains("Tax section") && receipt.contains("Thank you"));
        List<Message> inbox = call("inbox");                                                           // Strategy (email)
        assertTrue(inbox.get(0).text().startsWith("Thank you"));
        String statement = call("yearlyStatement", "donorId", me.getId(), "year", LocalDate.now().getYear()); // Iterator
        assertTrue(statement.endsWith("Total: 500.00 EGP"));
        assertTrue(viewRefreshes.get() >= 3, "the views were told about each change (MVC Observer)");
    }

    @Test
    void storyB_anEventChangesDate() {
        call("login", "username", "admin", "password", "admin");
        Event event = call("createEvent", "title", "Ramadan food boxes", "date", LocalDate.now().plusDays(5),
            "location", "Giza", "capacity", "30");
        assertEquals("PLANNED", event.getStatus());                                                    // State
        call("openEvent", "id", event.getId());
        call("logout");

        call("login", "username", "user", "password", "user");
        EventRegistration ticket = call("registerForEvent", "eventId", event.getId());
        assertNotNull(ticket.ticketCode());
        call("logout");

        call("login", "username", "admin", "password", "admin");
        call("updateEvent", "id", event.getId(), "title", event.getTitle(), "date", LocalDate.now().plusDays(6),
            "location", "Giza", "capacity", "30");                                                     // Observer
        List<AuditLog> audit = call("auditLog");
        assertTrue(audit.stream().anyMatch(a -> a.action().contains("date changed")));
        call("startEvent", "id", event.getId());
        call("markAttended", "registrationId", ticket.id());
        call("completeEvent", "id", event.getId());
        assertThrows(RuntimeException.class, () -> call("openEvent", "id", event.getId()));          // completed is final
        call("logout");

        call("login", "username", "user", "password", "user");
        List<Message> inbox = call("inbox");
        assertTrue(inbox.stream().anyMatch(m -> m.text().contains("date changed")));
    }

    @Test
    void storyC_adminWorksThenUndoes() {
        call("login", "username", "user", "password", "user");
        assertThrows(AuthException.class, () -> call("addLookup", "table", "skills", "name", "Driving")); // Proxy
        call("logout");

        call("login", "username", "admin", "password", "admin");
        call("addLookup", "table", "skills", "name", "Driving");
        assertTrue(facade.skills().stream().anyMatch(s -> s.name().equals("Driving")));

        NeedType food = facade.needTypes().stream().filter(n -> n.name().equals("Food")).findFirst().orElseThrow();
        Beneficiary family = call("addBeneficiary", "name", "Hassan family", "familySize", "5", "needType", food, "needLevel", "4");
        call("giveAid", "beneficiaryId", family.getId(), "item", "Food", "quantity", "2");          // Command
        assertEquals(1, facade.aidHistory(family.getId()).size());
        assertEquals("give 2 Food to beneficiary #" + family.getId(), call("nextUndo"));
        call("undo");
        assertEquals(0, facade.aidHistory(family.getId()).size());

        for (String type : List.of("DONATIONS", "VOLUNTEERS", "IMPACT")) {                           // Template Method
            String report = call("report", "type", type);
            assertTrue(report.startsWith("RESALA CHARITY") && report.endsWith("-- end of report --"));
        }
        call("setChannel", "channel", "SMS");                                                         // Strategy at runtime
        long userId = facade.users().stream().filter(u -> u.getUsername().equals("user")).findFirst().orElseThrow().getId();
        call("sendMessage", "userId", userId, "text", "Your food box is ready");
        call("logout");
        call("login", "username", "user", "password", "user");
        List<Message> inbox = call("inbox");
        assertEquals("SMS", inbox.get(0).channel());
    }
}
