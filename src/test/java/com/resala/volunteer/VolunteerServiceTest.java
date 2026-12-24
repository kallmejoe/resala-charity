package com.resala.volunteer;

import com.resala.TestApp;
import com.resala.TestDb;
import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.auth.User;
import com.resala.event.Event;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.controller.AppController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VolunteerServiceTest {

    private Connection conn;
    private EventService events;
    private VolunteerService volunteers;
    private Event outreach;

    @BeforeEach
    void setUp() {
        conn = TestDb.fresh();
        events = new EventService(conn);
        volunteers = new VolunteerService(conn, events);
        outreach = events.createEvent(new EventRequest("Clothes drive", LocalDate.now(), "Cairo", 50,
            TestDb.lookup(conn, "event_types", "Outreach")));
    }

    private Volunteer volunteer(String name, boolean available, boolean skilled, String preferredType) {
        Volunteer v = new Volunteer(0, 0, name, "01000000000", available);
        if (skilled) {
            v.setSkills(List.of(new Skill(TestDb.lookup(conn, "skills", "Packing"), "Packing")));
        }
        if (preferredType != null) {
            v.setPreferredTypes(List.of(new EventType(TestDb.lookup(conn, "event_types", preferredType), preferredType)));
        }
        return volunteers.addVolunteer(v);
    }

    @Test
    void onlyQualifiedVolunteersAreAssigned() {
        Volunteer ok = volunteer("Ok", true, true, "Outreach");
        assertNotNull(volunteers.assign(ok.getId(), outreach.getId(), "Sorting"));
        assertThrows(IllegalStateException.class, () -> volunteers.assign(ok.getId(), outreach.getId(), "Again"));
        assertThrows(IllegalStateException.class, () -> volunteers.assign(volunteer("Busy", false, true, null).getId(), outreach.getId(), "x"));
        assertThrows(IllegalStateException.class, () -> volunteers.assign(volunteer("NoSkill", true, false, null).getId(), outreach.getId(), "x"));
        assertThrows(IllegalStateException.class, () -> volunteers.assign(volunteer("Teacher", true, true, "Workshop").getId(), outreach.getId(), "x"));
    }

    @Test
    void hoursCountAfterTheEventStartsAndCertificateNeedsTwentyHours() {
        Volunteer v = volunteer("Hana", true, true, null);
        VolunteerAssignment a = volunteers.assign(v.getId(), outreach.getId(), "Packing");
        assertThrows(IllegalStateException.class, () -> volunteers.logHours(a.id(), 5));
        events.openEvent(outreach.getId());
        events.startEvent(outreach.getId());
        volunteers.logHours(a.id(), 12);
        assertThrows(IllegalStateException.class, () -> volunteers.getCertificate(v.getId()));
        volunteers.logHours(a.id(), 8);
        Certificate c = volunteers.getCertificate(v.getId());
        assertEquals(20, c.hours());
        assertEquals(Certificate.REQUIRED_HOURS, c.hours());
    }

    @Test
    void registerAccountWithRealEmailAndFallbackToLocal() {
        AppController app = new AppController(TestDb.fresh());

        User withEmail = app.account().register("salma", "salma@example.com", "secret123");
        assertEquals("salma", withEmail.getUsername());
        assertEquals("salma@example.com", withEmail.getEmail());

        User withoutEmail = app.account().register("tarek", "   ", "secret123");
        assertEquals("tarek@resala.local", withoutEmail.getEmail());
    }

    @Test
    void volunteerSelfServiceProfileUpdateAndEventSelfAssignment() {
        AppController app = new AppController(TestDb.fresh());

        TestApp.login(app, "admin", "admin");
        EventType outreachType = app.events().eventTypes().stream().filter(t -> t.name().equals("Outreach")).findFirst().orElseThrow();
        EventType workshopType = app.events().eventTypes().stream().filter(t -> t.name().equals("Workshop")).findFirst().orElseThrow();
        Skill packingSkill = app.volunteers().skills().stream().filter(s -> s.name().equals("Packing")).findFirst().orElseThrow();
        Skill teachingSkill = app.volunteers().skills().stream().filter(s -> s.name().equals("Teaching")).findFirst().orElseThrow();

        Event openEvt = app.events().createEvent(
            new EventRequest("Food Drive", LocalDate.now().plusDays(3), "Cairo", 20, outreachType.id()));
        app.events().openEvent(openEvt.getId());
        Event plannedEvt = app.events().createEvent(
            new EventRequest("Future Drive", LocalDate.now().plusDays(10), "Giza", 20, outreachType.id()));
        TestApp.logout(app);

        app.account().register("nadia", "nadia@example.com", "pw123");
        User nadia = TestApp.login(app, "nadia", "pw123");

        assertThrows(IllegalStateException.class, () -> app.volunteers().updateMyVolunteer("Nadia",
            "01012345678", true, List.of(packingSkill), List.of(outreachType)));
        assertThrows(IllegalStateException.class,
            () -> app.volunteers().volunteerForEvent(openEvt.getId(), "Helping"));

        Volunteer created = app.volunteers().becomeVolunteer("Nadia Ali", "01000000001",
            List.of(packingSkill), List.of(workshopType));
        assertTrue(created.isAvailable());
        long userId = nadia.getId();
        assertEquals(userId, created.getUserId());

        Volunteer updated = app.volunteers().updateMyVolunteer("Nadia M. Ali", "01099999999", true,
            List.of(packingSkill, teachingSkill), List.of(outreachType));
        assertEquals(created.getId(), updated.getId());
        assertEquals(userId, updated.getUserId());
        assertEquals("Nadia M. Ali", updated.getName());
        assertEquals("01099999999", updated.getPhone());
        assertEquals(2, updated.getSkills().size());
        assertEquals(1, updated.getPreferredTypes().size());
        assertEquals("Outreach", updated.getPreferredTypes().get(0).name());
        assertTrue(updated.isAvailable());

        assertThrows(IllegalStateException.class,
            () -> app.volunteers().volunteerForEvent(plannedEvt.getId(), "Packing"));

        VolunteerAssignment assignment = app.volunteers().volunteerForEvent(openEvt.getId(), "Sorting boxes");
        assertEquals(created.getId(), assignment.volunteerId());
        assertEquals(openEvt.getId(), assignment.eventId());
        assertEquals("Sorting boxes", assignment.task());

        Volunteer unavailable = app.volunteers().updateMyVolunteer("Nadia M. Ali", "01099999999", false,
            List.of(packingSkill), List.of());
        assertFalse(unavailable.isAvailable());
        assertEquals(userId, unavailable.getUserId());
    }

    @Test
    void anAssignmentWithLoggedHoursCannotBeRemoved() {
        Volunteer v = volunteer("Hana", true, true, null);
        VolunteerAssignment a = volunteers.assign(v.getId(), outreach.getId(), "Packing");
        events.openEvent(outreach.getId());
        events.startEvent(outreach.getId());
        volunteers.logHours(a.id(), 3);
        assertThrows(IllegalStateException.class, () -> volunteers.unassign(a.id()));
    }

    @Test
    void aVolunteerWithLoggedHoursCannotBeDeleted() {
        Volunteer v = volunteer("Hana", true, true, null);
        VolunteerAssignment a = volunteers.assign(v.getId(), outreach.getId(), "Packing");
        events.openEvent(outreach.getId());
        events.startEvent(outreach.getId());
        volunteers.logHours(a.id(), 3);
        assertThrows(IllegalStateException.class, () -> volunteers.deleteVolunteer(v.getId()));
        assertEquals(3, volunteers.getAssignment(a.id()).hours());

        Volunteer fresh = volunteer("NoHours", true, true, null);
        volunteers.deleteVolunteer(fresh.getId());
        assertThrows(IllegalArgumentException.class, () -> volunteers.getVolunteer(fresh.getId()));
    }
}
