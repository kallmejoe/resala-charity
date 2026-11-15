package com.resala.notification;

import com.resala.core.AuditLogManager;
import com.resala.event.EventRegistration;
import com.resala.model.Event;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class EventNotificationObserver implements EventObserver {

  private final Notifier notifier;
  private final Connection conn;

  public EventNotificationObserver(
    Connection c,
          Notifier notifier
  ) {
    this.conn = c;
    this.notifier = Objects.requireNonNull(notifier, "Notifier must not be null");
  }

  @Override
  public void onEventUpdated(Event event, String message) {
    List<EventRegistration> attendees = findByEvent(event.getId());

    AuditLogManager.getInstance().log(
        "Observer",
        "Events",
        "Observer Triggers",
        attendees.size() + " attendee(s) / volunteer(s)",
        "Event broadcast: " + event.getTitle(),
        "Observer Pattern triggered via EventSubject for event #" + event.getId() + " (" + event.getTitle() + ").\n"
        + "Status: " + event.getStatus() + "\nDate: " + event.getDate() + "\nMessage: " + message
        + "\nNotifying " + attendees.size() + " registered attendee(s) and volunteer(s)."
    );

    for (EventRegistration attendee : attendees) {
      if (attendee.getAttendeeEmail() != null && !attendee.getAttendeeEmail().isBlank()) {
        String subject = "Update regarding event: " + event.getTitle();
        String body = "Hello " + attendee.getAttendeeName() + ",\n" +
                      message + "\n" +
                      "Event Date: " + event.getDate() + " (Ticket: " + attendee.getTicketRef() + ")";
        notifier.send(attendee.getAttendeeEmail(), subject, body);
      }
    }
  }

  private List<EventRegistration> findByEvent(long eventId) {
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
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }
}
