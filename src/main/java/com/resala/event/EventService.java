package com.resala.event;

import com.resala.admin.EventType;
import com.resala.core.Db;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// observer pattern: tells the observers when an event changes
public class EventService implements EventSubject {

    private final Connection conn;
    private final List<EventObserver> observers = new ArrayList<>();

    public EventService(Connection conn) {
        this.conn = conn;
    }

    @Override
    public void registerObserver(EventObserver o) {
        if (!observers.contains(o)) {
            observers.add(o);
        }
    }

    @Override
    public void removeObserver(EventObserver o) {
        observers.remove(o);
    }

    @Override
    public void notifyObservers(Event event, String msg) {
        for (EventObserver o : List.copyOf(observers)) {
            o.update(event, msg);
        }
    }

    public Event createEvent(EventRequest data) {
        validate(data);
        if (data.date().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("The date cannot be in the past.");
        }
        long id = Db.insert(conn,
            "INSERT INTO events (title, event_type_id, date, location, capacity, status) VALUES (?, ?, ?, ?, ?, 'PLANNED')",
            data.title().trim(), data.typeId() > 0 ? data.typeId() : null, data.date(), data.location(), data.capacity());
        Event event = getEvent(id);
        notifyObservers(event, "Event created for " + event.getDate() + ".");
        return event;
    }

    public void updateEvent(long id, EventRequest data) {
        validate(data);
        Event before = getEvent(id);
        if (Event.COMPLETED.equals(before.getStatus())) {
            throw new IllegalStateException("A completed event cannot be edited.");
        }
        if (!data.date().equals(before.getDate()) && data.date().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("The new date cannot be in the past.");
        }
        long registered = Db.count(conn, "SELECT COUNT(*) FROM event_registrations WHERE event_id = ?", id);
        if (data.capacity() < registered) {
            throw new IllegalStateException("Capacity cannot be less than the " + registered + " people already registered.");
        }
        Db.update(conn, "UPDATE events SET title = ?, event_type_id = ?, date = ?, location = ?, capacity = ? WHERE id = ?",
            data.title().trim(), data.typeId() > 0 ? data.typeId() : null, data.date(), data.location(), data.capacity(), id);
        Event after = getEvent(id);
        String change = before.getDate().equals(after.getDate())
            ? "Event details were updated."
            : "The date changed from " + before.getDate() + " to " + after.getDate() + ".";
        notifyObservers(after, change);
    }

    // not allowed after the event started
    public void deleteEvent(long id) {
        Event event = getEvent(id);
        if (Event.ONGOING.equals(event.getStatus()) || Event.COMPLETED.equals(event.getStatus())) {
            throw new IllegalStateException("An event that has started cannot be deleted.");
        }
        notifyObservers(event, "The event was cancelled.");
        Db.update(conn, "DELETE FROM events WHERE id = ?", id);
    }

    public void openEvent(long id) {
        Event event = getEvent(id);
        event.open();
        saveStatusAndNotify(event, "Registration is now open.");
    }

    public void startEvent(long id) {
        Event event = getEvent(id);
        event.start();
        saveStatusAndNotify(event, "The event has started.");
    }

    public void completeEvent(long id) {
        Event event = getEvent(id);
        event.complete();
        saveStatusAndNotify(event, "The event is completed. Thank you for joining!");
    }

    // the state says if we can register, then we check the capacity
    public EventRegistration register(long eventId, long userId) {
        Event event = getEvent(eventId);
        event.register(userId);
        if (Db.count(conn, "SELECT COUNT(*) FROM event_registrations WHERE event_id = ? AND user_id = ?", eventId, userId) > 0) {
            throw new IllegalStateException("You are already registered for this event.");
        }
        if (Db.count(conn, "SELECT COUNT(*) FROM event_registrations WHERE event_id = ?", eventId) >= event.getCapacity()) {
            throw new IllegalStateException("The event is full.");
        }
        String ticket = "EVT" + eventId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        long id = Db.insert(conn, "INSERT INTO event_registrations (event_id, user_id, ticket_code) VALUES (?, ?, ?)",
            eventId, userId, ticket);
        return new EventRegistration(id, eventId, userId, ticket, false);
    }

    // frees the seat; not allowed after the event started
    public void cancelRegistration(long registrationId) {
        EventRegistration reg = getRegistration(registrationId);
        String status = getEvent(reg.eventId()).getStatus();
        if (Event.ONGOING.equals(status) || Event.COMPLETED.equals(status)) {
            throw new IllegalStateException("A registration cannot be cancelled after the event started.");
        }
        Db.update(conn, "DELETE FROM event_registrations WHERE id = ?", registrationId);
    }

    public void markAttended(long registrationId) {
        EventRegistration reg = getRegistration(registrationId);
        String status = getEvent(reg.eventId()).getStatus();
        if (!Event.ONGOING.equals(status) && !Event.COMPLETED.equals(status)) {
            throw new IllegalStateException("Attendance is taken once the event has started.");
        }
        Db.update(conn, "UPDATE event_registrations SET attended = 1 WHERE id = ?", registrationId);
    }

    public void sendReminder(long eventId) {
        Event event = getEvent(eventId);
        notifyObservers(event, "Reminder: see you on " + event.getDate()
            + (event.getLocation() == null ? "" : " at " + event.getLocation()) + ".");
    }

    public Event getEvent(long id) {
        return Db.one(conn, SELECT_EVENT + " WHERE e.id = ?", this::event, id)
            .orElseThrow(() -> new IllegalArgumentException("Event #" + id + " not found."));
    }

    public List<Event> listEvents() {
        return Db.list(conn, SELECT_EVENT + " ORDER BY e.date", this::event);
    }

    public List<Event> listOpenEvents() {
        return Db.list(conn, SELECT_EVENT + " WHERE e.status = 'OPEN' ORDER BY e.date", this::event);
    }

    public List<EventRegistration> registrationsFor(long eventId) {
        return Db.list(conn, SELECT_REG + " WHERE event_id = ? ORDER BY id", EventService::registration, eventId);
    }

    public List<EventRegistration> registrationsOfUser(long userId) {
        return Db.list(conn, SELECT_REG + " WHERE user_id = ? ORDER BY id DESC", EventService::registration, userId);
    }

    public EventRegistration getRegistration(long id) {
        return Db.one(conn, SELECT_REG + " WHERE id = ?", EventService::registration, id)
            .orElseThrow(() -> new IllegalArgumentException("Registration #" + id + " not found."));
    }

    public List<EventType> listEventTypes() {
        return Db.list(conn, "SELECT id, name FROM event_types ORDER BY name", rs -> new EventType(rs.getLong(1), rs.getString(2)));
    }

    private void saveStatusAndNotify(Event event, String message) {
        Db.update(conn, "UPDATE events SET status = ? WHERE id = ?", event.getStatus(), event.getId());
        notifyObservers(event, message);
    }

    private static void validate(EventRequest data) {
        if (data == null || data.title() == null || data.title().isBlank()) {
            throw new IllegalArgumentException("Title is required.");
        }
        if (data.date() == null) {
            throw new IllegalArgumentException("Date is required.");
        }
        if (data.capacity() <= 0) {
            throw new IllegalArgumentException("Capacity must be at least 1.");
        }
    }

    private static final String SELECT_EVENT =
        "SELECT e.id, e.title, e.date, e.location, e.capacity, e.status, t.id AS type_id, t.name AS type_name "
        + "FROM events e LEFT JOIN event_types t ON t.id = e.event_type_id";
    private static final String SELECT_REG = "SELECT id, event_id, user_id, ticket_code, attended FROM event_registrations";

    private Event event(ResultSet rs) throws SQLException {
        long typeId = rs.getLong("type_id");
        EventType type = rs.wasNull() ? null : new EventType(typeId, rs.getString("type_name"));
        return new Event(rs.getLong("id"), rs.getString("title"), LocalDate.parse(rs.getString("date")),
            rs.getString("location"), rs.getInt("capacity"), type, rs.getString("status"));
    }

    private static EventRegistration registration(ResultSet rs) throws SQLException {
        return new EventRegistration(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4), rs.getInt(5) == 1);
    }
}
