package com.resala.facade;

import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// users can't do admin actions
class FacadeAccessTest {

    @Test
    void aUserCannotUseStaffActionsOrSomeoneElsesDonations() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        Donor walkIn = facade.addDonor(new Donor(0, 0, "Walk-in donor", null, null));
        Donation theirs = facade.donate("CHECK", DonationRequest.check(walkIn.getId(), 100, "C-1", "NBE"));
        facade.logout();

        facade.login("user", "user");
        assertThrows(IllegalStateException.class, facade::listDonors);
        assertThrows(IllegalStateException.class, () -> facade.receipt(theirs.getId(), false, false));
        assertThrows(IllegalStateException.class, () -> facade.donate("ONLINE", DonationRequest.online(walkIn.getId(), 50)));
        assertNotNull(facade.donate("ONLINE", DonationRequest.online(facade.myDonor().getId(), 50)));
    }

    @Test
    void undoIsClearedWhenSomeoneElseLogsIn() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("user", "user");
        facade.donate("ONLINE", DonationRequest.online(facade.myDonor().getId(), 50));
        facade.logout();

        facade.login("admin", "admin");
        assertFalse(facade.canUndo());
    }

    @Test
    void giveAidBlocksTheSameItemEvenWithSpacesAround() {
        Connection conn = TestDb.fresh();
        ResalaFacade facade = new ResalaFacade(conn);
        facade.login("admin", "admin");
        NeedType food = new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food");
        Beneficiary b = facade.addBeneficiary(new Beneficiary(0, "Family A", 3, food, 3, LocalDate.now()));

        facade.giveAid(b.getId(), "Food", 1);
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> facade.giveAid(b.getId(), " Food ", 1));
        assertEquals("This beneficiary already received Food in the last 30 days.", e.getMessage());
        assertEquals(1, facade.aidHistory(b.getId()).size());
        assertTrue(facade.undo().startsWith("give 1 Food"));
        assertFalse(facade.canUndo());
    }

    @Test
    void aMessageToAMissingUserIsRefused() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> facade.sendMessage(999999, "x"));
        assertEquals("User #999999 not found.", ex.getMessage());
    }

    @Test
    void anUnknownReportTypeIsRefused() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        assertThrows(IllegalArgumentException.class, () -> facade.report("anything-unknown"));
        assertThrows(IllegalArgumentException.class, () -> facade.report(null));
        assertNotNull(facade.report("volunteers"));
    }

    @Test
    void aUserCanCancelOnlyTheirOwnTicketBeforeTheEventStarts() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        Event event = facade.createEvent(new EventRequest("Food boxes", LocalDate.now().plusDays(7), "Giza", 1, 0));
        facade.openEvent(event.getId());
        facade.registerAccount("mona", "mona@test.local", "secret123");
        facade.logout();

        facade.login("mona", "secret123");
        EventRegistration monas = facade.registerForEvent(event.getId());
        facade.logout();

        // someone else's ticket is refused
        facade.login("user", "user");
        assertThrows(IllegalStateException.class, () -> facade.cancelRegistration(monas.id()));
        assertThrows(IllegalStateException.class, () -> facade.registerForEvent(event.getId()), "the event is full");
        facade.logout();

        // her own ticket works, she gets a message, and the seat is free again
        facade.login("mona", "secret123");
        facade.cancelRegistration(monas.id());
        assertTrue(facade.myRegistrations().isEmpty());
        assertTrue(facade.getInbox().toString().contains("Your registration was cancelled"));
        facade.logout();

        facade.login("user", "user");
        EventRegistration mine = facade.registerForEvent(event.getId());
        facade.logout();

        // not even an admin can cancel once the event started
        facade.login("admin", "admin");
        facade.startEvent(event.getId());
        assertThrows(IllegalStateException.class, () -> facade.cancelRegistration(mine.id()));
        assertEquals(1, facade.registrationsFor(event.getId()).size());
    }
}
