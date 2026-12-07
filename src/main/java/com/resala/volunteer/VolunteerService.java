package com.resala.volunteer;

import com.resala.core.AuditLogManager;
import com.resala.event.EventRegistration;
import com.resala.model.Event;
import com.resala.model.Skill;
import com.resala.model.Volunteer;
import com.resala.model.VolunteerEventAssignment;
import com.resala.volunteer.helpers.CertificateGenerator;
import com.resala.volunteer.helpers.VolunteerSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class VolunteerService {

  private final Connection conn;
  private final CertificateGenerator certificateGenerator;

  public VolunteerService(Connection conn) {
    this.conn = conn;
    this.certificateGenerator = new CertificateGenerator();
  }

  public Volunteer create(Volunteer request) {
    validate(request);
    Volunteer volunteer = new Volunteer(
            request.getName().trim(),
            isNull(request.getEmail()),
            isNull(request.getPhone()),
            request.isAvailable()
    );
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO volunteers (name, email, phone, available) VALUES (?, ?, ?, ?)",
              new String[]{"id"});
      ps.setString(1, volunteer.getName());
      ps.setString(2, volunteer.getEmail());
      ps.setString(3, volunteer.getPhone());
      ps.setInt(4, volunteer.isAvailable() ? 1 : 0);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        volunteer.setId((int) keys.getLong(1));
      }
      return volunteer;
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public Volunteer update(int id, Volunteer request) {
    validate(request);
    Volunteer volunteer = getVolunteer(id);
    volunteer.setName(request.getName().trim());
    volunteer.setEmail(isNull(request.getEmail()));
    volunteer.setPhone(isNull(request.getPhone()));
    volunteer.setAvailable(request.isAvailable());
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
              "UPDATE volunteers SET name=?, email=?, phone=?, available=? WHERE id=?");
      ps.setString(1, volunteer.getName());
      ps.setString(2, volunteer.getEmail());
      ps.setString(3, volunteer.getPhone());
      ps.setInt(4, volunteer.isAvailable() ? 1 : 0);
      ps.setInt(5, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Volunteer not found: #" + id);
      }
      return volunteer;
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public void delete(int id) {
    getVolunteer(id);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM volunteers WHERE id=?");
      ps.setInt(1, id);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Volunteer not found: #" + id);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public void setAvailability(int id, boolean available) {
    getVolunteer(id);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE volunteers SET available=? WHERE id=?");
      ps.setInt(1, available ? 1 : 0);
      ps.setInt(2, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Volunteer not found: #" + id);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<Volunteer> listVolunteers() {
    List<Volunteer> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM volunteers ORDER BY name");
      rs = ps.executeQuery();
      while (rs.next()) {
        Volunteer v = new Volunteer(
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getInt("available") == 1
        );
        v.setId(rs.getInt("id"));
        list.add(v);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public Volunteer getVolunteer(int id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM volunteers WHERE id=?");
      ps.setInt(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        Volunteer v = new Volunteer(
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getInt("available") == 1
        );
        v.setId(rs.getInt("id"));
        return v;
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new IllegalArgumentException("Volunteer not found: #" + id);
  }

  public Optional<Volunteer> findByEmail(String email) {
    if (email == null || email.isBlank()) {
      return Optional.empty();
    }
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM volunteers WHERE LOWER(email) = LOWER(?) ORDER BY id ASC LIMIT 1");
      ps.setString(1, email.trim());
      rs = ps.executeQuery();
      if (rs.next()) {
        Volunteer v = new Volunteer(
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getInt("available") == 1
        );
        v.setId(rs.getInt("id"));
        return Optional.of(v);
      }
      return Optional.empty();
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<Skill> listSkills() {
    List<Skill> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM skills ORDER BY name");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(new Skill(rs.getInt("id"), rs.getString("name")));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public Skill getSkill(int skillId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM skills WHERE id=?");
      ps.setInt(1, skillId);
      rs = ps.executeQuery();
      if (rs.next()) {
        return new Skill(rs.getInt("id"), rs.getString("name"));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new IllegalArgumentException("Skill not found: #" + skillId);
  }

  public Skill createSkill(String name) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Skill name is required");
    }
    String cleanName = name.trim();
    if (findSkillByName(cleanName) != null) {
      throw new IllegalStateException("Skill already exists: " + cleanName);
    }
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement("INSERT INTO skills (name) VALUES (?)", new String[]{"id"});
      ps.setString(1, cleanName);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        Skill skill = new Skill(keys.getInt(1), cleanName);
        return skill;
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new RuntimeException("No generated keys returned");
  }

  public Skill renameSkill(int skillId, String newName) {
    if (newName == null || newName.isBlank()) {
      throw new IllegalArgumentException("Skill name is required");
    }
    getSkill(skillId);
    String cleanName = newName.trim();
    Skill existing = findSkillByName(cleanName);
    if (existing != null && existing.getId() != skillId) {
      throw new IllegalStateException("Skill already exists: " + cleanName);
    }
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE skills SET name=? WHERE id=?");
      ps.setString(1, cleanName);
      ps.setInt(2, skillId);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Skill not found: #" + skillId);
      }
      return getSkill(skillId);
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public void deleteSkill(int skillId) {
    getSkill(skillId);
    if (isSkillInUse(skillId)) {
      throw new IllegalStateException(
              "Cannot delete skill #" + skillId + ": it is assigned to volunteers or used in an assignment");
    }
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM skills WHERE id=?");
      ps.setInt(1, skillId);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Skill not found: #" + skillId);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<Skill> getVolunteerSkills(int volunteerId) {
    getVolunteer(volunteerId);
    List<Skill> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT s.* FROM skills s JOIN volunteer_skills vs ON vs.skill_id = s.id WHERE vs.volunteer_id = ? ORDER BY s.name");
      ps.setInt(1, volunteerId);
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(new Skill(rs.getInt("id"), rs.getString("name")));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public void addSkill(int volunteerId, int skillId) {
    getVolunteer(volunteerId);
    getSkill(skillId);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("INSERT OR IGNORE INTO volunteer_skills (volunteer_id, skill_id) VALUES (?, ?)");
      ps.setInt(1, volunteerId);
      ps.setInt(2, skillId);
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public void removeSkill(int volunteerId, int skillId) {
    getVolunteer(volunteerId);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM volunteer_skills WHERE volunteer_id=? AND skill_id=?");
      ps.setInt(1, volunteerId);
      ps.setInt(2, skillId);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Volunteer does not have this skill");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<Volunteer> searchBySkill(int skillId) {
    getSkill(skillId);
    List<Volunteer> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT DISTINCT v.* FROM volunteers v JOIN volunteer_skills vs ON vs.volunteer_id = v.id WHERE vs.skill_id = ? ORDER BY v.name");
      ps.setInt(1, skillId);
      rs = ps.executeQuery();
      while (rs.next()) {
        Volunteer v = new Volunteer(
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getInt("available") == 1
        );
        v.setId(rs.getInt("id"));
        list.add(v);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public List<Event> listEvents() {
    List<Event> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM events ORDER BY date DESC, id DESC");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapEvent(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public List<Event> listOpenEvents() {
    List<Event> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT * FROM events WHERE status = 'OPEN' AND date >= date('now') ORDER BY date ASC");
      rs = ps.executeQuery();
      while (rs.next()) {
        Event event = mapEvent(rs);
        int registered = countRegistered(event.getId());
        if (registered < event.getCapacity()) {
          list.add(event);
        }
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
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

  public VolunteerEventAssignment assign(int volunteerId, int eventId, int skillId) {
    Volunteer volunteer = getVolunteer(volunteerId);
    Event event = getEvent(eventId);
    Skill skill = getSkill(skillId);

    validateAssignment(volunteer, event, skill);

    int registered = countRegistered(eventId);
    if (registered >= event.getCapacity()) {
      throw new IllegalStateException("Event is full (" + event.getCapacity() + " spots)");
    }

    Optional<EventRegistration> existing = findRegistrationByVolunteerAndEvent(volunteerId, eventId);
    if (existing.isEmpty()) {
      String ticketRef = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
      PreparedStatement ps = null;
      ResultSet keys = null;
      try {
        ps = conn.prepareStatement(
                "INSERT INTO event_registrations (event_id, attendee_name, attendee_email, ticket_ref, checked_in, volunteer_id, skill_id) VALUES (?, ?, ?, ?, 0, ?, ?)",
                new String[]{"id"});
        ps.setLong(1, eventId);
        ps.setString(2, volunteer.getName());
        ps.setString(3, volunteer.getEmail());
        ps.setString(4, ticketRef);
        ps.setInt(5, volunteerId);
        ps.setInt(6, skillId);
        ps.executeUpdate();
        keys = ps.getGeneratedKeys();
        if (keys.next()) {
          long regId = keys.getLong(1);
          EventRegistration reg = new EventRegistration(
                  regId,
                  eventId,
                  volunteer.getName(),
                  volunteer.getEmail(),
                  ticketRef,
                  false,
                  volunteerId,
                  skillId
          );
        }
      } catch (SQLException e) {
        throw new RuntimeException("Database error: " + e.getMessage(), e);
      } finally {
        try { if (keys != null) keys.close(); } catch (SQLException e) {}
        try { if (ps != null) ps.close(); } catch (SQLException e) {}
      }
    }

    VolunteerEventAssignment assignment = new VolunteerEventAssignment(
            0,
            volunteerId,
            eventId,
            skillId,
            event.getDate(),
            0
    );
    assignment.setEventTitle(event.getTitle());
    assignment.setSkillName(skill.getName());
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO volunteer_hours (volunteer_id, event_id, skill_id, work_date, hours) VALUES (?, ?, ?, ?, ?)",
              new String[]{"id"});
      ps.setInt(1, volunteerId);
      ps.setInt(2, eventId);
      ps.setInt(3, skillId);
      ps.setString(4, event.getDate().toString());
      ps.setInt(5, 0);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        assignment.setId((int) keys.getLong(1));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }

    AuditLogManager.getInstance().log(
            "Unified Registration",
            "Volunteers / Events",
            "Observer Triggers",
            volunteer.getName() + " (" + volunteer.getEmail() + ")",
            "Volunteer registered to " + event.getTitle(),
            "Volunteer registered for Event #" + event.getId() + " (" + event.getTitle() + ")\n"
                    + "Assigned Skill: " + skill.getName() + " (ID: #" + skill.getId() + ")\n"
                    + "Capacity Check: passed\n"
                    + "Volunteer Availability: confirmed (true)\n"
                    + "Skill Requirement: confirmed"
    );

    return assignment;
  }

  public VolunteerEventAssignment getAssignment(int assignmentId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT vh.*, e.title AS event_title, s.name AS skill_name "
                      + "FROM volunteer_hours vh "
                      + "JOIN events e ON e.id = vh.event_id "
                      + "JOIN skills s ON s.id = vh.skill_id "
                      + "WHERE vh.id=?");
      ps.setInt(1, assignmentId);
      rs = ps.executeQuery();
      if (rs.next()) {
        VolunteerEventAssignment assignment = new VolunteerEventAssignment(
                rs.getInt("id"),
                rs.getInt("volunteer_id"),
                rs.getInt("event_id"),
                rs.getInt("skill_id"),
                LocalDate.parse(rs.getString("work_date")),
                rs.getInt("hours")
        );
        assignment.setEventTitle(rs.getString("event_title"));
        assignment.setSkillName(rs.getString("skill_name"));
        return assignment;
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new IllegalArgumentException("Assignment not found: #" + assignmentId);
  }

  public List<VolunteerEventAssignment> listAssignments(int volunteerId) {
    getVolunteer(volunteerId);
    List<VolunteerEventAssignment> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT vh.*, e.title AS event_title, s.name AS skill_name "
                      + "FROM volunteer_hours vh "
                      + "JOIN events e ON e.id = vh.event_id "
                      + "JOIN skills s ON s.id = vh.skill_id "
                      + "WHERE vh.volunteer_id=? ORDER BY vh.work_date DESC, vh.id DESC");
      ps.setInt(1, volunteerId);
      rs = ps.executeQuery();
      while (rs.next()) {
        VolunteerEventAssignment assignment = new VolunteerEventAssignment(
                rs.getInt("id"),
                rs.getInt("volunteer_id"),
                rs.getInt("event_id"),
                rs.getInt("skill_id"),
                LocalDate.parse(rs.getString("work_date")),
                rs.getInt("hours")
        );
        assignment.setEventTitle(rs.getString("event_title"));
        assignment.setSkillName(rs.getString("skill_name"));
        list.add(assignment);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public Optional<EventRegistration> getEventRegistration(int volunteerId, long eventId) {
    return findRegistrationByVolunteerAndEvent(volunteerId, eventId);
  }

  private Optional<EventRegistration> findRegistrationByVolunteerAndEvent(int volunteerId, long eventId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT * FROM event_registrations WHERE volunteer_id=? AND event_id=?");
      ps.setInt(1, volunteerId);
      ps.setLong(2, eventId);
      rs = ps.executeQuery();
      if (rs.next()) {
        EventRegistration reg = new EventRegistration(
                rs.getLong("id"),
                rs.getLong("event_id"),
                rs.getString("attendee_name"),
                rs.getString("attendee_email"),
                rs.getString("ticket_ref"),
                rs.getInt("checked_in") == 1,
                rs.getInt("volunteer_id"),
                rs.getInt("skill_id")
        );
        return Optional.of(reg);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return Optional.empty();
  }

  public int creditVolunteerHours(Event event, int volunteerId) {
    if (event == null || event.getHours() <= 0) {
      return 0;
    }
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
              "UPDATE volunteer_hours SET hours=? WHERE event_id=? AND volunteer_id=? AND hours<?");
      ps.setInt(1, event.getHours());
      ps.setInt(2, (int) event.getId());
      ps.setInt(3, volunteerId);
      ps.setInt(4, event.getHours());
      int credited = ps.executeUpdate();
      if (credited > 0) {
        AuditLogManager.getInstance().log(
                "Event Check-In",
                "Volunteers / Events",
                "Observer Triggers",
                "Volunteer #" + volunteerId,
                "Hours credited for " + event.getTitle(),
                "Event #" + event.getId() + " (" + event.getTitle() + ") check-in.\n"
                        + "Credited " + event.getHours() + " hour(s) to volunteer #" + volunteerId + "."
        );
      }
      return credited;
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public VolunteerSummary summary(int volunteerId) {
    getVolunteer(volunteerId);
    List<VolunteerEventAssignment> assignments = listAssignments(volunteerId);
    double total = 0;
    Map<String, Double> byEvent = new LinkedHashMap<>();
    for (VolunteerEventAssignment assignment : assignments) {
      if (assignment.getHours() <= 0) continue;
      total += assignment.getHours();
      String eventName = assignment.getEventTitle() == null
              ? "Event #" + assignment.getEventId()
              : assignment.getEventTitle();
      byEvent.merge(eventName, assignment.getHours(), Double::sum);
    }
    return new VolunteerSummary(total, byEvent);
  }

  public String certificate(int volunteerId) {
    Volunteer volunteer = getVolunteer(volunteerId);
    return certificateGenerator.generate(volunteer, summary(volunteerId));
  }

  private Event getEvent(int eventId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM events WHERE id=?");
      ps.setInt(1, eventId);
      rs = ps.executeQuery();
      if (rs.next()) {
        return mapEvent(rs);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new IllegalArgumentException("Event not found: #" + eventId);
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

  private void validateAssignment(Volunteer volunteer, Event event, Skill skill) {
    if (!volunteer.isAvailable()) {
      throw new IllegalStateException("Volunteer is not available for assignment");
    }
    boolean hasSkill = false;
    for (Skill s : getVolunteerSkills(volunteer.getId())) {
      if (s.getId() == skill.getId()) {
        hasSkill = true;
        break;
      }
    }
    if (!hasSkill) {
      throw new IllegalStateException(
              "Volunteer does not have the required skill: " + skill.getName()
      );
    }
    if (event.getStatus() == Event.Status.DRAFT) {
      throw new IllegalStateException("Cannot register a volunteer for a draft event");
    }
    if (event.getStatus() == Event.Status.CLOSED) {
      throw new IllegalStateException("Cannot register a volunteer for a closed event");
    }
    if (event.getDate().isBefore(LocalDate.now())) {
      throw new IllegalStateException("Cannot register a volunteer for a past event");
    }
    if (hasAssignment(volunteer.getId(), (int) event.getId())) {
      throw new IllegalStateException("Volunteer is already registered for this event");
    }
  }

  private boolean hasAssignment(int volunteerId, int eventId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT 1 FROM volunteer_hours WHERE volunteer_id=? AND event_id=?");
      ps.setInt(1, volunteerId);
      ps.setInt(2, eventId);
      rs = ps.executeQuery();
      return rs.next();
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  private boolean isSkillInUse(int skillId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT (SELECT COUNT(*) FROM volunteer_skills WHERE skill_id = ?) + (SELECT COUNT(*) FROM volunteer_hours WHERE skill_id = ?)");
      ps.setInt(1, skillId);
      ps.setInt(2, skillId);
      rs = ps.executeQuery();
      if (rs.next()) {
        return rs.getInt(1) > 0;
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return false;
  }

  private Skill findSkillByName(String name) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM skills WHERE name = ? COLLATE NOCASE");
      ps.setString(1, name);
      rs = ps.executeQuery();
      if (rs.next()) {
        return new Skill(rs.getInt("id"), rs.getString("name"));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return null;
  }

  private void validate(Volunteer request) {
    if (request.getName() == null || request.getName().isBlank()) {
      throw new IllegalArgumentException("Volunteer name is required");
    }
  }

  private String isNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}