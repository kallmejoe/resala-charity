package com.resala.event;

import com.resala.model.Event;
import com.resala.notification.EventObserver;
import com.resala.notification.EventSubject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EventService implements EventSubject {

  private final Connection conn;
  private final List<EventObserver> observers = new ArrayList<>();

  public EventService(Connection c1, Connection c2) {
    this.conn = c1;
  }

  @Override
  public void addObserver(EventObserver observer) {
    observers.add(observer);
  }

  @Override
  public void removeObserver(EventObserver observer) {
    observers.remove(observer);
  }

  private void notifyObservers(Event event, String message) {
    for (EventObserver observer : observers) {
      observer.onEventUpdated(event, message);
    }
  }

  public Event create(EventRequest request) {
    validate(request);
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO events (title, event_type_id, date, capacity, hours, status, description) VALUES (?, ?, ?, ?, ?, ?, ?)",
              new String[]{"id"});
      ps.setString(1, request.title().trim());
      ps.setInt(2, request.eventTypeId());
      ps.setString(3, request.date().toString());
      ps.setInt(4, request.capacity());
      ps.setInt(5, request.hours());
      ps.setString(6, Event.Status.DRAFT.name());
      ps.setString(7, request.description());
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        long id = keys.getLong(1);
        return new Event(
                id,
                request.title().trim(),
                request.eventTypeId(),
                request.date(),
                request.capacity(),
                request.hours(),
                Event.Status.DRAFT,
                request.description()
        );
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new RuntimeException("No generated keys returned");
  }

  public Event update(long id, EventRequest request) {
    Event event = getEvent(id);
    validate(request);

    int registered = countRegistered(id);
    if (request.capacity() < registered) {
      throw new EventException(
              EventError.CAPACITY_BELOW_REGISTERED,
              "(requested: " + request.capacity() + ", registered: " + registered + ")"
      );
    }

    boolean dateChanged = !event.getDate().equals(request.date());
    event.setTitle(request.title().trim());
    event.setEventTypeId(request.eventTypeId());
    event.setDate(request.date());
    event.setCapacity(request.capacity());
    event.setHours(request.hours());
    event.setDescription(request.description());

    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
              "UPDATE events SET title=?, event_type_id=?, date=?, capacity=?, hours=?, status=?, description=? WHERE id=?");
      ps.setString(1, event.getTitle());
      ps.setInt(2, event.getEventTypeId());
      ps.setString(3, event.getDate().toString());
      ps.setInt(4, event.getCapacity());
      ps.setInt(5, event.getHours());
      ps.setString(6, event.getStatus().name());
      ps.setString(7, event.getDescription());
      ps.setLong(8, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new EventException(EventError.PERSISTENCE_FAILURE, null);
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }

    String message = dateChanged
            ? "Event has been rescheduled. New date: " + event.getDate()
            : "Event details have been updated.";
    notifyObservers(event, message);

    return event;
  }

  private int countRegistered(long eventId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT COUNT(*) FROM event_registrations WHERE event_id=?");
      ps.setLong(1, eventId);
      rs = ps.executeQuery();
      if (rs.next()) {
        return rs.getInt(1);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return 0;
  }

  public void delete(long id) {
    Event event = getEvent(id);
    if (event.getStatus() != Event.Status.DRAFT) {
      throw new EventException(EventError.DELETE_NON_DRAFT, null);
    }
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM events WHERE id=?");
      ps.setLong(1, id);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new EventException(EventError.PERSISTENCE_FAILURE, null);
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public Event open(long id) {
    Event event = getEvent(id);
    if (event.getStatus() == Event.Status.OPEN) {
      throw new EventException(EventError.EVENT_ALREADY_OPEN, null);
    }
    if (event.getStatus() == Event.Status.CLOSED) {
      throw new EventException(EventError.EVENT_CLOSED_FINAL, null);
    }
    event.setStatus(Event.Status.OPEN);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE events SET status=? WHERE id=?");
      ps.setString(1, event.getStatus().name());
      ps.setLong(2, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new EventException(EventError.PERSISTENCE_FAILURE, null);
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    notifyObservers(event, "Event registration is now OPEN.");
    return event;
  }

  public Event close(long id) {
    Event event = getEvent(id);
    if (event.getStatus() != Event.Status.OPEN) {
      throw new EventException(EventError.EVENT_NOT_OPEN, null);
    }
    event.setStatus(Event.Status.CLOSED);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE events SET status=? WHERE id=?");
      ps.setString(1, event.getStatus().name());
      ps.setLong(2, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new EventException(EventError.PERSISTENCE_FAILURE, null);
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    notifyObservers(event, "The event has now been closed for registrations.");
    return event;
  }

  public EventRegistration register(long eventId, String attendeeName, String attendeeEmail) {
    Event event = getEvent(eventId);
    if (event.getStatus() != Event.Status.OPEN) {
      throw new EventException(EventError.REGISTRATION_CLOSED, null);
    }
    if (attendeeName == null || attendeeName.isBlank()) {
      throw new EventException(EventError.ATTENDEE_NAME_REQUIRED, null);
    }
    int registered = countRegistered(eventId);
    if (registered >= event.getCapacity()) {
      throw new EventException(
              EventError.EVENT_FULL,
              "(" + event.getCapacity() + " spots)"
      );
    }
    String ticketRef = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO event_registrations (event_id, attendee_name, attendee_email, ticket_ref, checked_in, volunteer_id, skill_id) VALUES (?, ?, ?, ?, 0, NULL, NULL)",
              new String[]{"id"});
      ps.setLong(1, eventId);
      ps.setString(2, attendeeName.trim());
      if (attendeeEmail == null || attendeeEmail.isBlank()) {
        ps.setNull(3, java.sql.Types.VARCHAR);
      } else {
        ps.setString(3, attendeeEmail.trim());
      }
      ps.setString(4, ticketRef);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        long id = keys.getLong(1);
        return new EventRegistration(
                id,
                eventId,
                attendeeName.trim(),
                attendeeEmail == null || attendeeEmail.isBlank() ? null : attendeeEmail.trim(),
                ticketRef,
                false
        );
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new RuntimeException("No generated keys returned");
  }
  public void sendReminder(long id) {
    Event event = getEvent(id);
    notifyObservers(event, "Reminder: " + event.getTitle() + " is on " + event.getDate() + ".");
  }

  public void checkIn(long registrationId) {
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE event_registrations SET checked_in=1 WHERE id=?");
      ps.setLong(1, registrationId);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new EventException(EventError.REGISTRATION_NOT_FOUND, "#" + registrationId);
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public EventRegistration getRegistration(long id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM event_registrations WHERE id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        int volunteerIdVal = rs.getInt("volunteer_id");
        Integer volunteerId = rs.wasNull() ? null : volunteerIdVal;
        int skillIdVal = rs.getInt("skill_id");
        Integer skillId = rs.wasNull() ? null : skillIdVal;
        return new EventRegistration(
                rs.getLong("id"),
                rs.getLong("event_id"),
                rs.getString("attendee_name"),
                rs.getString("attendee_email"),
                rs.getString("ticket_ref"),
                rs.getInt("checked_in") == 1,
                volunteerId,
                skillId
        );
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new EventException(EventError.REGISTRATION_NOT_FOUND, "#" + id);
  }


  public List<Event> findAll() {
    List<Event> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM events ORDER BY date DESC, id DESC");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapEvent(rs));
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  private Event mapEvent(ResultSet rs) throws SQLException {
    return new Event(
            rs.getLong("id"),
            rs.getString("title"),
            rs.getInt("event_type_id"),
            LocalDate.parse(rs.getString("date")),
            rs.getInt("capacity"),
            rs.getInt("hours"),
            Event.Status.valueOf(rs.getString("status")),
            rs.getString("description")
    );
  }

  public Event getEvent(long id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM events WHERE id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return mapEvent(rs);
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new EventException(EventError.EVENT_NOT_FOUND, "#" + id);
  }

  public List<EventRegistration> getRegistrations(long eventId) {
    List<EventRegistration> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM event_registrations WHERE event_id=? ORDER BY id");
      ps.setLong(1, eventId);
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(new EventRegistration(
                rs.getLong("id"),
                rs.getLong("event_id"),
                rs.getString("attendee_name"),
                rs.getString("attendee_email"),
                rs.getString("ticket_ref"),
                rs.getInt("checked_in") == 1
        ));
      }
    } catch (SQLException e) {
      throw new EventException(EventError.PERSISTENCE_FAILURE, null, e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public String attendanceReport(long eventId) {
    Event event = getEvent(eventId);
    List<EventRegistration> regs = getRegistrations(eventId);
    long attended = 0;
    for (EventRegistration reg : regs) {
      if (reg.isCheckedIn()) {
        attended++;
      }
    }
    long noShow = regs.size() - attended;
    return String.join("\n",
            "RESALA CHARITY — Attendance Report",
            "----------------------------------------",
            "Event    : " + event.getTitle(),
            "Date     : " + event.getDate(),
            "Status   : " + event.getStatus(),
            "----------------------------------------",
            "Registered : " + regs.size() + " / " + event.getCapacity(),
            "Attended   : " + attended,
            "No-show    : " + noShow
    );
  }
  private static final String LINE = "----------------------------------------";

  private void validate(EventRequest req) {
    if (req.title() == null || req.title().isBlank())
      throw new EventException(EventError.TITLE_REQUIRED, null);
    if (req.date() == null)
      throw new EventException(EventError.DATE_REQUIRED, null);
    if (req.eventTypeId() <= 0)
      throw new EventException(EventError.INVALID_EVENT_TYPE, null);
    if (req.capacity() <= 0)
      throw new EventException(EventError.INVALID_CAPACITY, null);
    if (req.hours() <= 0)
      throw new EventException(EventError.INVALID_HOURS, null);
  }
}
