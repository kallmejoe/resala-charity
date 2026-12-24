package com.resala.controller;

import com.resala.TestApp;
import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.volunteer.Volunteer;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static com.resala.TestApp.login;
import static com.resala.TestApp.logout;
import static org.junit.jupiter.api.Assertions.*;

// the proxies on the real app: a member can only use their own things
class AccessProxyTest {

    @Test
    void nothingWorksBeforeLogin() {
        AppController app = TestApp.fresh();
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> app.events().listEvents());
        assertEquals("Please log in first.", e.getMessage());
    }

    @Test
    void aUserCannotUseStaffActionsOrSomeoneElsesDonations() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        Donor walkIn = app.donations().addDonor(new Donor(0, 0, "Walk-in donor", null, null));
        Donation theirs = app.donations().donate(DonationType.CHECK, new DonationRequest(walkIn.getId(), 100, 0, "C-1", "NBE", null, 0));
        Donation pending = app.donations().donate(DonationType.ONLINE, online(walkIn.getId(), 80));
        logout(app);

        login(app, "user", "user");
        IllegalStateException staff = assertThrows(IllegalStateException.class, () -> app.donations().listDonors());
        assertEquals("Only an admin can do this.", staff.getMessage());
        assertThrows(IllegalStateException.class, () -> app.donations().receipt(theirs.getId(), false, false));
        assertThrows(IllegalStateException.class,
            () -> app.donations().pay(pending.getId(), "CARD", "4111111111111111"));
        assertThrows(IllegalStateException.class,
            () -> app.donations().yearlyStatement(walkIn.getId(), LocalDate.now().getYear()));
        assertThrows(IllegalStateException.class,
            () -> app.donations().donate(DonationType.ONLINE, online(walkIn.getId(), 50)));

        Donor me = app.donations().myDonor();
        Donation mine = app.donations().donate(DonationType.ONLINE, online(me.getId(), 50));
        assertTrue(app.donations().pay(mine.getId(), "CARD", "4111111111111111").isPaid());
        assertNotNull(app.donations().receipt(mine.getId(), false, false));
        assertNotNull(app.donations().yearlyStatement(me.getId(), LocalDate.now().getYear()));
        logout(app);

        // the refused payment did not go through, and an admin can open any receipt
        login(app, "admin", "admin");
        assertEquals(1, app.donations().paymentHistory().size());
        assertNotNull(app.donations().receipt(theirs.getId(), false, false));
    }

    @Test
    void aUserCanOnlySeeTheirOwnVolunteerProfile() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        Volunteer other = app.volunteers().addVolunteer(new Volunteer(0, 0, "Hana", null, true));
        logout(app);

        login(app, "user", "user");
        assertThrows(IllegalStateException.class, () -> app.volunteers().assignmentsOf(other.getId()));
        assertThrows(IllegalStateException.class, () -> app.volunteers().certificate(other.getId()));
        Volunteer me = app.volunteers().becomeVolunteer("Me", null, List.of(), List.of());
        assertTrue(app.volunteers().assignmentsOf(me.getId()).isEmpty());
        assertThrows(IllegalStateException.class, () -> app.volunteers().assignmentsOf(other.getId()));
    }

    @Test
    void giveAidBlocksTheSameItemEvenWithSpacesAround() {
        Connection conn = TestDb.fresh();
        AppController app = new AppController(conn);
        login(app, "admin", "admin");
        NeedType food = new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food");
        Beneficiary b = app.beneficiaries().addBeneficiary(new Beneficiary(0, "Family A", 3, food, 3, LocalDate.now()));

        app.beneficiaries().giveAid(b.getId(), "Food", 1);
        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> app.beneficiaries().giveAid(b.getId(), " Food ", 1));
        assertEquals("This beneficiary already received Food in the last 30 days.", e.getMessage());
        assertEquals(1, app.beneficiaries().aidHistory(b.getId()).size());
        assertTrue(app.beneficiaries().undoAid().startsWith("give 1 Food"));
        assertNull(app.beneficiaries().nextAidUndo());
    }

    @Test
    void aMessageToAMissingUserIsRefused() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> app.admin().sendMessage(999999, "x"));
        assertEquals("User #999999 not found.", ex.getMessage());
    }

    @Test
    void aUserCanCancelOnlyTheirOwnTicketBeforeTheEventStarts() {
        AppController app = TestApp.fresh();
        login(app, "admin", "admin");
        Event event = app.events().createEvent(new EventRequest("Food boxes", LocalDate.now().plusDays(7), "Giza", 1, 0));
        app.events().openEvent(event.getId());
        app.account().register("mona", "mona@test.local", "secret123");
        logout(app);

        login(app, "mona", "secret123");
        EventRegistration monas = app.events().registerForEvent(event.getId());
        logout(app);

        // someone else's ticket is refused
        login(app, "user", "user");
        assertThrows(IllegalStateException.class, () -> app.events().cancelRegistration(monas.id()));
        assertThrows(IllegalStateException.class, () -> app.events().registerForEvent(event.getId()), "the event is full");
        logout(app);

        // her own ticket works, she gets a message, and the seat is free again
        login(app, "mona", "secret123");
        app.events().cancelRegistration(monas.id());
        assertTrue(app.events().myRegistrations().isEmpty());
        assertTrue(app.account().inbox().toString().contains("Your registration was cancelled"));
        logout(app);

        login(app, "user", "user");
        EventRegistration mine = app.events().registerForEvent(event.getId());
        logout(app);

        // not even an admin can cancel once the event started
        login(app, "admin", "admin");
        app.events().startEvent(event.getId());
        assertThrows(IllegalStateException.class, () -> app.events().cancelRegistration(mine.id()));
        assertEquals(1, app.events().registrationsFor(event.getId()).size());
    }

    private static DonationRequest online(long donorId, double amount) {
        return new DonationRequest(donorId, amount, 0, null, null, null, 0);
    }
}
