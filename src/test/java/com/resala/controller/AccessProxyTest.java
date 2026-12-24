package com.resala.controller;

import com.resala.TestApp;
import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static com.resala.TestApp.call;
import static com.resala.TestApp.login;
import static com.resala.TestApp.logout;
import static org.junit.jupiter.api.Assertions.*;

// the proxy in front of each controller lets only the right people through
class AccessProxyTest {

    @Test
    void nothingWorksBeforeLogin() {
        AppController app = TestApp.fresh();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> call(app, "listEvents"));
        assertEquals("Please log in first.", e.getMessage());
        IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class, () -> call(app, "fly"));
        assertEquals("Unknown action: fly", unknown.getMessage());
    }

    @Test
    void aUserCannotUseStaffActionsOrSomeoneElsesDonations() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        Donor walkIn = call(app, "addDonor", "name", "Walk-in donor");
        Donation theirs = call(app, "donate", "type", "CHECK", "donorId", walkIn.getId(), "amount", 100,
            "checkNumber", "C-1", "bankName", "NBE");
        logout(app);

        login(app, "user", "user");
        IllegalStateException staff = assertThrows(IllegalStateException.class, () -> call(app, "listDonors"));
        assertEquals("Only an admin can do this.", staff.getMessage());
        assertThrows(IllegalStateException.class, () -> call(app, "users"));
        assertThrows(IllegalStateException.class, () -> call(app, "undoAid"));
        assertThrows(IllegalStateException.class,
            () -> call(app, "receipt", "donationId", theirs.getId(), "tax", false, "thanks", false));
        assertThrows(IllegalStateException.class,
            () -> call(app, "donate", "type", "ONLINE", "donorId", walkIn.getId(), "amount", 50));
        Donor me = call(app, "myDonor");
        assertNotNull(call(app, "donate", "type", "ONLINE", "donorId", me.getId(), "amount", 50));
    }

    @Test
    void anUnknownDonationTypeIsRefused() {
        AppController app = TestApp.fresh();
        login(app, "user", "user");
        Donor me = call(app, "myDonor");
        IllegalArgumentException wrong = assertThrows(IllegalArgumentException.class,
            () -> call(app, "donate", "type", "CHEK", "donorId", me.getId(), "amount", 50));
        assertEquals("Unknown donation type: CHEK", wrong.getMessage());
        assertThrows(IllegalArgumentException.class, () -> call(app, "donate", "donorId", me.getId(), "amount", 50));
    }

    @Test
    void giveAidBlocksTheSameItemEvenWithSpacesAround() {
        Connection conn = TestDb.fresh();
        AppController app = new AppController(conn);
        login(app, "admin", "admin");
        NeedType food = new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food");
        Beneficiary b = call(app, "addBeneficiary", "name", "Family A", "familySize", 3, "needType", food, "needLevel", 3);

        call(app, "giveAid", "beneficiaryId", b.getId(), "item", "Food", "quantity", 1);
        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> call(app, "giveAid", "beneficiaryId", b.getId(), "item", " Food ", "quantity", 1));
        assertEquals("This beneficiary already received Food in the last 30 days.", e.getMessage());
        assertEquals(1, TestApp.<List<?>>call(app, "aidHistory", "beneficiaryId", b.getId()).size());
        assertTrue(TestApp.<String>call(app, "undoAid").startsWith("give 1 Food"));
        assertNull(call(app, "nextAidUndo"));
    }

    @Test
    void aMessageToAMissingUserIsRefused() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> call(app, "sendMessage", "userId", 999999, "text", "x"));
        assertEquals("User #999999 not found.", ex.getMessage());
    }

    @Test
    void anUnknownReportTypeIsRefused() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        assertThrows(IllegalArgumentException.class, () -> call(app, "report", "type", "anything-unknown"));
        assertThrows(IllegalArgumentException.class, () -> call(app, "report"));
        assertNotNull(call(app, "report", "type", "volunteers"));
    }

    @Test
    void aUserCanCancelOnlyTheirOwnTicketBeforeTheEventStarts() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        Event event = call(app, "createEvent", "title", "Food boxes", "date", LocalDate.now().plusDays(7),
            "location", "Giza", "capacity", 1);
        call(app, "openEvent", "id", event.getId());
        call(app, "register", "username", "mona", "email", "mona@test.local", "password", "secret123");
        logout(app);

        login(app, "mona", "secret123");
        EventRegistration monas = call(app, "registerForEvent", "eventId", event.getId());
        logout(app);

        // someone else's ticket is refused
        login(app, "user", "user");
        assertThrows(IllegalStateException.class, () -> call(app, "cancelRegistration", "registrationId", monas.id()));
        assertThrows(IllegalStateException.class, () -> call(app, "registerForEvent", "eventId", event.getId()),
            "the event is full");
        logout(app);

        // her own ticket works, she gets a message, and the seat is free again
        login(app, "mona", "secret123");
        call(app, "cancelRegistration", "registrationId", monas.id());
        assertTrue(TestApp.<List<?>>call(app, "myRegistrations").isEmpty());
        assertTrue(call(app, "inbox").toString().contains("Your registration was cancelled"));
        logout(app);

        login(app, "user", "user");
        EventRegistration mine = call(app, "registerForEvent", "eventId", event.getId());
        logout(app);

        // not even an admin can cancel once the event started
        login(app, "admin", "admin");
        call(app, "startEvent", "id", event.getId());
        assertThrows(IllegalStateException.class, () -> call(app, "cancelRegistration", "registrationId", mine.id()));
        assertEquals(1, TestApp.<List<?>>call(app, "registrationsFor", "eventId", event.getId()).size());
    }
}
