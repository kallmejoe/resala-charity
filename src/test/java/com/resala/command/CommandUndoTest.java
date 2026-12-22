package com.resala.command;

import com.resala.TestApp;
import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.controller.AppController;
import com.resala.event.Event;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// undo works, newest first
class CommandUndoTest {

    @Test
    void undoesInReverseOrder() {
        Connection conn = TestDb.fresh();
        EventService events = new EventService(conn);
        VolunteerService volunteers = new VolunteerService(conn, events);
        BeneficiaryService beneficiaries = new BeneficiaryService(conn);
        CommandManager commands = new CommandManager();

        Event event = events.createEvent(new EventRequest("Workshop", LocalDate.now(), "Alex", 20, 0));
        Volunteer v = new Volunteer(0, 0, "Ali", null, true);
        v.setSkills(List.of(new Skill(TestDb.lookup(conn, "skills", "Teaching"), "Teaching")));
        v = volunteers.addVolunteer(v);
        Beneficiary b = beneficiaries.addBeneficiary(new Beneficiary(0, "Family A", 3,
            new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food"), 3, LocalDate.now()));

        commands.run(new AssignVolunteerCommand(volunteers, v.getId(), event.getId(), "Teaching"));
        commands.run(new RecordDistributionCommand(beneficiaries, b.getId(), null, "Food", 2));
        assertEquals(1, volunteers.assignmentsOf(v.getId()).size());
        assertEquals(1, beneficiaries.history(b.getId()).size());

        assertTrue(commands.undo().startsWith("give 2 Food"));
        assertEquals(0, beneficiaries.history(b.getId()).size());
        assertTrue(commands.undo().startsWith("assign volunteer"));
        assertEquals(0, volunteers.assignmentsOf(v.getId()).size());
        assertFalse(commands.canUndo());
        assertThrows(IllegalStateException.class, commands::undo);
    }

    @Test
    void theVolunteersAndAidPagesHaveTheirOwnUndoLists() {
        Connection conn = TestDb.fresh();
        AppController app = new AppController(conn);
        TestApp.login(app, "admin", "admin");
        Event event = TestApp.call(app, "createEvent", "title", "Workshop", "date", LocalDate.now().plusDays(3),
            "capacity", 20);
        Skill teaching = new Skill(TestDb.lookup(conn, "skills", "Teaching"), "Teaching");
        Volunteer ali = TestApp.call(app, "addVolunteer", "name", "Ali", "skills", List.of(teaching));
        NeedType food = new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food");
        Beneficiary family = TestApp.call(app, "addBeneficiary", "name", "Family A", "familySize", 3,
            "needType", food, "needLevel", 3);

        TestApp.call(app, "assignVolunteer", "volunteerId", ali.getId(), "eventId", event.getId());
        TestApp.call(app, "giveAid", "beneficiaryId", family.getId(), "item", "Food", "quantity", 2);

        // undo on the volunteers page undoes the assignment, even though giving aid came later
        String undone = TestApp.call(app, "undoVolunteers");
        assertTrue(undone.startsWith("assign volunteer"));
        assertNull(TestApp.call(app, "nextVolunteerUndo"));
        assertTrue(TestApp.<String>call(app, "nextAidUndo").startsWith("give 2 Food"));

        // a new login starts with empty undo lists
        TestApp.logout(app);
        TestApp.login(app, "admin", "admin");
        assertNull(TestApp.call(app, "nextAidUndo"));
    }
}
