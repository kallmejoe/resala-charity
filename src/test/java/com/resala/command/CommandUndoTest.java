package com.resala.command;

import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** COMMAND: each action is an object the CommandManager can undo, newest first. */
class CommandUndoTest {

    @Test
    void undoesInReverseOrder() {
        Connection conn = TestDb.fresh();
        DonationService donations = new DonationService(conn, new Notifier(conn, new EmailStrategy()));
        EventService events = new EventService(conn);
        VolunteerService volunteers = new VolunteerService(conn, events);
        BeneficiaryService beneficiaries = new BeneficiaryService(conn);
        CommandManager commands = new CommandManager();

        Donor donor = donations.addDonor(new Donor(0, 0, "Nour", null, null));
        Event event = events.createEvent(new EventRequest("Workshop", LocalDate.now(), "Alex", 20, 0));
        Volunteer v = new Volunteer(0, 0, "Ali", null, true);
        v.setSkills(List.of(new Skill(TestDb.lookup(conn, "skills", "Teaching"), "Teaching")));
        v = volunteers.addVolunteer(v);
        Beneficiary b = beneficiaries.addBeneficiary(new Beneficiary(0, "Family A", 3,
            new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food"), 3, LocalDate.now()));

        commands.run(new RecordDonationCommand(donations, "ONLINE", DonationRequest.online(donor.getId(), 100)));
        commands.run(new AssignVolunteerCommand(volunteers, v.getId(), event.getId(), "Teaching"));
        commands.run(new RecordDistributionCommand(beneficiaries, b.getId(), null, "Food", 2));
        assertEquals(1, donations.allDonations().size());
        assertEquals(1, volunteers.assignmentsOf(v.getId()).size());
        assertEquals(1, beneficiaries.history(b.getId()).size());

        assertTrue(commands.undo().startsWith("give 2 Food"));
        assertEquals(0, beneficiaries.history(b.getId()).size());
        commands.undo();
        assertEquals(0, volunteers.assignmentsOf(v.getId()).size());
        commands.undo();
        assertEquals(0, donations.allDonations().size());
        assertFalse(commands.canUndo());
        assertThrows(IllegalStateException.class, commands::undo);
    }
    @Test
    void undoRefusesToRemoveADonationThatIsAlreadyPaid() {
        Connection conn = TestDb.fresh();
        DonationService donations = new DonationService(conn, new Notifier(conn, new EmailStrategy()));
        Donor donor = donations.addDonor(new Donor(0, 0, "Nour", null, null));

        RecordDonationCommand check = new RecordDonationCommand(donations, "CHECK", DonationRequest.check(donor.getId(), 100, "C1", "NBE"));
        RecordDonationCommand goods = new RecordDonationCommand(donations, "IN_KIND", DonationRequest.inKind(donor.getId(), 50, "Rice", 5));
        check.execute();
        goods.execute();

        RecordDonationCommand[] paid = {check, goods};
        for (RecordDonationCommand cmd : paid) {
            try {
                cmd.undo();
                fail("expected undo of a paid donation to be refused");
            } catch (IllegalStateException e) {
                assertEquals("A paid donation cannot be removed.", e.getMessage());
            }
        }
        assertEquals(2, donations.allDonations().size());

        RecordDonationCommand online = new RecordDonationCommand(donations, "ONLINE", DonationRequest.online(donor.getId(), 70));
        online.execute();
        online.undo();
        assertEquals(2, donations.allDonations().size());
    }
    /** On purpose: a command whose undo fails is dropped, so undo never gets stuck on it. */
    @Test
    void aFailedUndoDropsThatCommandAndTheNextUndoStillWorks() {
        Connection conn = TestDb.fresh();
        DonationService donations = new DonationService(conn, new Notifier(conn, new EmailStrategy()));
        CommandManager commands = new CommandManager();
        Donor donor = donations.addDonor(new Donor(0, 0, "Nour", null, null));

        RecordDonationCommand online = new RecordDonationCommand(donations, "ONLINE", DonationRequest.online(donor.getId(), 70));
        commands.run(online);
        commands.run(new RecordDonationCommand(donations, "CHECK", DonationRequest.check(donor.getId(), 100, "C1", "NBE")));

        try {
            commands.undo();
            fail("expected undo of the paid check donation to fail");
        } catch (IllegalStateException e) {
            assertEquals("A paid donation cannot be removed.", e.getMessage());
        }
        assertTrue(commands.canUndo());
        assertEquals("record donation #" + online.getDonation().getId(), commands.peek());

        commands.undo();
        assertFalse(commands.canUndo());
        assertEquals(1, donations.allDonations().size());
    }
}
