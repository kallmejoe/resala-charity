package com.resala.facade;

import com.resala.TestDb;
import com.resala.auth.AuthException;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.Donor;
import org.junit.jupiter.api.Test;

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
    void aUserCanChangeTheirOwnPassword() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("user", "user");
        assertThrows(RuntimeException.class, () -> facade.changePassword("wrong", "secret1"));
        facade.changePassword("user", "secret1");
        facade.logout();
        assertNotNull(facade.login("user", "secret1"));
    }
}
