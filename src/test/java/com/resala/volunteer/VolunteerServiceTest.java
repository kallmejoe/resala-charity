package com.resala.volunteer;

import com.resala.TestDb;
import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.event.Event;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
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
}
