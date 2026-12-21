package com.resala.event;

import com.resala.TestDb;
import com.resala.auth.SessionManager;
import com.resala.core.Db;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EventStateObserverTest {

    private Connection conn;
    private Notifier notifier;
    private EventService events;
    private long userId;

    @BeforeEach
    void setUp() {
        conn = TestDb.fresh();
        notifier = new Notifier(conn, new EmailStrategy());
        events = new EventService(conn);
        new AttendeeNotificationObserver(events, notifier, conn);
        new AuditObserver(events, conn, new SessionManager());
        userId = TestDb.user(conn, "omar");
    }

    private Event newEvent(int capacity) {
        return events.createEvent(new EventRequest("Ramadan food boxes", LocalDate.now().plusDays(7), "Giza", capacity,
            TestDb.lookup(conn, "event_types", "Outreach")));
    }

    @Test
    void stateObjectsControlTheLifecycle() {
        Event e = newEvent(10);
        assertEquals("PLANNED", e.getStatus());
        assertThrows(IllegalStateException.class, () -> events.register(e.getId(), userId)); // not open yet
        assertThrows(IllegalStateException.class, () -> events.startEvent(e.getId()));
        events.openEvent(e.getId());
        assertEquals("OPEN", events.getEvent(e.getId()).getStatus());
        events.startEvent(e.getId());
        assertThrows(IllegalStateException.class, () -> events.register(e.getId(), userId)); // already started
        events.completeEvent(e.getId());
        assertEquals("COMPLETED", events.getEvent(e.getId()).getStatus());
        assertThrows(IllegalStateException.class, () -> events.openEvent(e.getId()));
    }

    @Test
    void registrationGivesATicketAndRespectsCapacity() {
        Event e = newEvent(1);
        events.openEvent(e.getId());
        EventRegistration r = events.register(e.getId(), userId);
        assertTrue(r.ticketCode().startsWith("EVT" + e.getId() + "-"));
        assertThrows(IllegalStateException.class, () -> events.register(e.getId(), userId));               // twice
        assertThrows(IllegalStateException.class, () -> events.register(e.getId(), TestDb.user(conn, "x"))); // full
    }

    @Test
    void observersHearAboutChanges() {
        Event e = newEvent(10);
        events.openEvent(e.getId());
        events.register(e.getId(), userId);
        int before = notifier.inbox(userId).size();

        events.updateEvent(e.getId(), new EventRequest(e.getTitle(), e.getDate().plusDays(1), "Giza", 10, 0));
        events.sendReminder(e.getId());

        assertEquals(before + 2, notifier.inbox(userId).size());
        assertTrue(notifier.inbox(userId).get(1).text().contains("date changed"));
        assertTrue(Db.count(conn, "SELECT COUNT(*) FROM audit_log WHERE action LIKE '%date changed%'") == 1);
    }

    @Test
    void removedObserverIsNoLongerTold() {
        Event e = newEvent(10);
        EventObserver spy = new EventObserver() {
            int calls;
            @Override public void update(Event event, String msg) { calls++; }
            @Override public String toString() { return String.valueOf(calls); }
        };
        events.registerObserver(spy);
        events.sendReminder(e.getId());
        events.removeObserver(spy);
        events.sendReminder(e.getId());
        assertEquals("1", spy.toString());
    }

    @Test
    void eventRulesProtectRegistrationsAndHistory() {
        EventRequest past = new EventRequest("Old", LocalDate.now().minusDays(1), "Giza", 5, 0);
        assertThrows(IllegalArgumentException.class, () -> events.createEvent(past));

        Event e = newEvent(2);
        events.openEvent(e.getId());
        events.register(e.getId(), userId);
        events.register(e.getId(), TestDb.user(conn, "mona"));
        assertThrows(IllegalStateException.class,
            () -> events.updateEvent(e.getId(), new EventRequest(e.getTitle(), e.getDate(), "Giza", 1, 0))); // 2 registered

        events.startEvent(e.getId());
        assertThrows(IllegalStateException.class, () -> events.deleteEvent(e.getId())); // keeps attendance and hours
    }
}
