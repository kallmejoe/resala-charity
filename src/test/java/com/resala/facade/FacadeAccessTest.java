package com.resala.facade;

import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.auth.AuthException;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.Donor;
import com.resala.volunteer.Volunteer;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Staff actions need an admin, a USER only sees their own things, and undo belongs to whoever is logged in. */
class FacadeAccessTest {

    @Test
    void aUserCannotUseStaffActionsOrSomeoneElsesDonations() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        Donor walkIn = facade.addDonor(new Donor(0, 0, "Walk-in donor", null, null));
        Donation theirs = facade.donate("CHECK", DonationRequest.check(walkIn.getId(), 100, "C-1", "NBE"));
        facade.logout();

        facade.login("user", "user");
        assertThrows(AuthException.class, facade::listDonors);
        assertThrows(AuthException.class, () -> facade.receipt(theirs.getId(), false, false));
        assertThrows(AuthException.class, () -> facade.donate("ONLINE", DonationRequest.online(walkIn.getId(), 50)));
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
        assertTrue(facade.undo().startsWith("give 1 Food")); // only the first aid was recorded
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
        assertNotNull(facade.report("volunteers")); // the type is not case-sensitive
    }

    @Test
    void becomeVolunteerWithNoSkillsOrPreferencesGiven() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("user", "user");
        Volunteer v = facade.becomeVolunteer("Mona", "01000000000", null, null);
        assertTrue(v.getSkills().isEmpty());
        assertTrue(v.getPreferredTypes().isEmpty());
    }

    @Test
    void aUserCannotSeeSomeoneElsesVolunteerOrDonorRecords() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        Volunteer other = facade.addVolunteer(new Volunteer(0, 0, "Other volunteer", "01000000000", true));
        Donor otherDonor = facade.addDonor(new Donor(0, 0, "Other donor", null, null));
        facade.logout();

        facade.login("user", "user");
        Volunteer mine = facade.becomeVolunteer("Me", "01000000001", null, null);
        int year = LocalDate.now().getYear();
        assertThrows(AuthException.class, () -> facade.certificate(other.getId()));
        assertThrows(AuthException.class, () -> facade.assignmentsOf(other.getId()));
        assertThrows(AuthException.class, () -> facade.yearlyStatement(otherDonor.getId(), year));
        // their own records still work
        assertTrue(facade.assignmentsOf(mine.getId()).isEmpty());
        assertNotNull(facade.yearlyStatement(facade.myDonor().getId(), year));
    }

    @Test
    void everyReportWorksOnAFreshDatabase() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        String[] types = {"DONATIONS", "VOLUNTEERS", "IMPACT"};
        for (String type : types) {
            String text = facade.report(type);
            assertTrue(text.startsWith("RESALA CHARITY"), type);
        }
    }
}
