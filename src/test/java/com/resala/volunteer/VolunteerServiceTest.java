package com.resala.volunteer;

import com.resala.TestDb;
import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.auth.User;
import com.resala.event.Event;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.facade.ResalaFacade;
import com.resala.gui.AppController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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
        assertThrows(IllegalStateException.class, () -> volunteers.logHours(a.id(), 5)); // event not started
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
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        AppController controller = new AppController(facade);

        User withEmail = (User) controller.handle("register", Map.of(
            "username", "salma",
            "email", "salma@example.com",
            "password", "secret123"
        ));
        assertEquals("salma", withEmail.getUsername());
        assertEquals("salma@example.com", withEmail.getEmail());

        User withoutEmail = facade.registerAccount("tarek", "   ", "secret123");
        assertEquals("tarek@resala.local", withoutEmail.getEmail());
    }

    @Test
    void volunteerSelfServiceProfileUpdateAndEventSelfAssignment() {
        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        AppController controller = new AppController(facade);

        // Create an open event and a planned event as admin
        facade.login("admin", "admin");
        EventType outreachType = facade.eventTypes().stream().filter(t -> t.name().equals("Outreach")).findFirst().orElseThrow();
        EventType workshopType = facade.eventTypes().stream().filter(t -> t.name().equals("Workshop")).findFirst().orElseThrow();
        Skill packingSkill = facade.skills().stream().filter(s -> s.name().equals("Packing")).findFirst().orElseThrow();
        Skill teachingSkill = facade.skills().stream().filter(s -> s.name().equals("Teaching")).findFirst().orElseThrow();

        Event openEvt = facade.createEvent(new EventRequest("Food Drive", LocalDate.now().plusDays(3), "Cairo", 20, outreachType.id()));
        facade.openEvent(openEvt.getId());
        Event plannedEvt = facade.createEvent(new EventRequest("Future Drive", LocalDate.now().plusDays(10), "Giza", 20, outreachType.id()));
        facade.logout();

        // Register a fresh user and verify self-service guards before becoming a volunteer
        facade.registerAccount("nadia", "nadia@example.com", "pw123");
        facade.login("nadia", "pw123");

        assertThrows(IllegalStateException.class,
            () -> facade.updateMyVolunteer("Nadia", "01012345678", List.of(packingSkill), List.of(outreachType), true));
        assertThrows(IllegalStateException.class,
            () -> facade.volunteerForEvent(openEvt.getId(), "Helping"));

        Volunteer created = facade.becomeVolunteer("Nadia Ali", "01000000001", List.of(packingSkill), List.of(workshopType));
        assertTrue(created.isAvailable());
        long userId = facade.currentUser().getId();
        assertEquals(userId, created.getUserId());

        // Update profile via controller, changing preferences so Outreach is allowed and availability is preserved
        Volunteer updated = (Volunteer) controller.handle("updateMyVolunteer", Map.of(
            "name", "Nadia M. Ali",
            "phone", "01099999999",
            "skills", List.of(packingSkill, teachingSkill),
            "preferences", List.of(outreachType),
            "available", true
        ));
        assertEquals(created.getId(), updated.getId());
        assertEquals(userId, updated.getUserId());
        assertEquals("Nadia M. Ali", updated.getName());
        assertEquals("01099999999", updated.getPhone());
        assertEquals(2, updated.getSkills().size());
        assertEquals(1, updated.getPreferredTypes().size());
        assertEquals("Outreach", updated.getPreferredTypes().get(0).name());
        assertTrue(updated.isAvailable());

        // Cannot volunteer for PLANNED event
        assertThrows(IllegalStateException.class,
            () -> controller.handle("volunteerForEvent", Map.of("eventId", plannedEvt.getId(), "task", "Packing")));

        // Can volunteer for OPEN event
        VolunteerAssignment assignment = (VolunteerAssignment) controller.handle("volunteerForEvent", Map.of(
            "eventId", openEvt.getId(),
            "task", "Sorting boxes"
        ));
        assertEquals(created.getId(), assignment.volunteerId());
        assertEquals(openEvt.getId(), assignment.eventId());
        assertEquals("Sorting boxes", assignment.task());

        // Setting available=false preserves userId and prevents new assignment
        Volunteer unavailable = facade.updateMyVolunteer("Nadia M. Ali", "01099999999", List.of(packingSkill), List.of(), false);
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
        assertEquals(3, volunteers.getAssignment(a.id()).hours()); // the hours are still there

        Volunteer fresh = volunteer("NoHours", true, true, null);
        volunteers.deleteVolunteer(fresh.getId()); // no hours: deleting is still allowed
        assertThrows(IllegalArgumentException.class, () -> volunteers.getVolunteer(fresh.getId()));
    }

    @Test
    void nineteenHoursIsNotEnoughForACertificateButTwentyIs() {
        Volunteer v = volunteer("Hana", true, true, null);
        VolunteerAssignment a = volunteers.assign(v.getId(), outreach.getId(), "Packing");
        events.openEvent(outreach.getId());
        events.startEvent(outreach.getId());
        volunteers.logHours(a.id(), 19);
        assertThrows(IllegalStateException.class, () -> volunteers.getCertificate(v.getId()));
        volunteers.logHours(a.id(), 1);
        assertEquals(20, volunteers.getCertificate(v.getId()).hours());
    }
}
