package com.resala.volunteer;

import static org.junit.jupiter.api.Assertions.*;

import com.resala.auth.Role;
import com.resala.auth.SecurityContext;
import com.resala.auth.User;
import com.resala.controller.EventController;
import com.resala.event.EventError;
import com.resala.event.EventException;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.event.EventTypeService;
import com.resala.model.Event;
import com.resala.model.Skill;
import com.resala.model.Volunteer;
import com.resala.model.VolunteerEventAssignment;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VolunteerEventIntegrationTest {

  private Connection conn;
  private EventService eventService;
  private EventController eventController;
  private VolunteerService volunteerService;

  @BeforeEach
  void setUp() throws Exception {
    SecurityContext.getInstance().setCurrentUser(
      new User(1L, "admin", "admin@resala.local", "admin", Role.ADMIN, true, "2026-01-01")
    );
    conn = DriverManager.getConnection("jdbc:sqlite::memory:");
    runSchema(conn);

    eventService = new EventService(conn, conn);
    volunteerService = new VolunteerService(conn);
    eventController = new EventController(
      eventService,
      new EventTypeService(conn),
      volunteerService
    );
  }

  @AfterEach
  void tearDown() throws Exception {
    SecurityContext.getInstance().clear();
    if (conn != null && !conn.isClosed()) {
      conn.close();
    }
  }

  @Test
  void volunteerRegistrationCreatesEventRegistrationForAvailableSkilledVolunteer() throws Exception {
    // 1. Create an available volunteer
    Volunteer volunteer = saveVolunteer(new Volunteer("Sarah Ahmed", "sarah@example.com", "0100000000", true));
    assertTrue(volunteer.isAvailable());

    // 2. Create a skill and add it to the volunteer's profile
    Skill skill = createSkillFor(volunteer, "Packing Aid");

    // 3. Create open event
    Event event = eventService.create(new EventRequest(
      "Ramadan Food Drive",
      1,
      LocalDate.now().plusDays(5),
      50,
      4,
      "Food drive packing"
    ));
    eventService.open(event.getId());

    // 4. Register volunteer to event
    VolunteerEventAssignment assignment = volunteerService.assign(
      volunteer.getId(),
      (int) event.getId(),
      skill.getId()
    );

    assertNotNull(assignment);
    assertEquals(event.getId(), assignment.getEventId());
    assertEquals(skill.getId(), assignment.getSkillId());

    // 5. Verify volunteer remains available
    Volunteer updatedVolunteer = volunteerService.getVolunteer(volunteer.getId());
    assertTrue(updatedVolunteer.isAvailable(), "Volunteer must be available when assigned");

    // 6. Verify the assignment uses a skill the volunteer already has
    List<Skill> volunteerSkills = volunteerService.getVolunteerSkills(volunteer.getId());
    assertEquals(1, volunteerSkills.size());
    assertEquals("Packing Aid", volunteerSkills.get(0).getName());

    // 7. Verify unified EventRegistration was created in event_registrations
    Optional<EventRegistration> regOpt = findRegistrationByVolunteerAndEvent(volunteer.getId(), event.getId());
    assertTrue(regOpt.isPresent(), "Event registration should exist for volunteer");
    EventRegistration reg = regOpt.get();
    assertEquals("Sarah Ahmed", reg.getAttendeeName());
    assertEquals("sarah@example.com", reg.getAttendeeEmail());
    assertNotNull(reg.getTicketRef());
    assertEquals(8, reg.getTicketRef().length());
    assertEquals(volunteer.getId(), reg.getVolunteerId());
    assertEquals(skill.getId(), reg.getSkillId());
    assertFalse(reg.isCheckedIn());

    // 8. Verify event capacity count includes the volunteer
    assertEquals(1, countRegistered(event.getId()));
  }

  @Test
  void registrationFailsWhenEventCapacityIsFull() throws Exception {
    // 1. Create an event with capacity = 1
    Event event = eventService.create(new EventRequest(
      "Small Workshop",
      1,
      LocalDate.now().plusDays(2),
      1,
      3,
      "Limited spots"
    ));
    eventService.open(event.getId());

    // 2. Normal attendee registers first
    eventService.register(event.getId(), "Attendee One", "one@example.com");
    assertEquals(1, countRegistered(event.getId()));

    // 3. Volunteer attempts to register
    Volunteer volunteer = saveVolunteer(new Volunteer("Vol One", "vol@example.com", "123", true));
    Skill skill = createSkillFor(volunteer, "Tutoring Kids");

    IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
      volunteerService.assign(volunteer.getId(), (int) event.getId(), skill.getId())
    );
    assertTrue(ex.getMessage().contains("Event is full"));
  }

  @Test
  void checkInCreditsHoursAndUnlocksCertificateAtTwenty() throws Exception {
    Volunteer volunteer = saveVolunteer(
      new Volunteer("Mona Hassan", "mona@example.com", "0100000001", true)
    );
    Skill skill = createSkillFor(volunteer, "Event Support");

    Event event = eventService.create(new EventRequest(
      "Community Day",
      1,
      LocalDate.now().plusDays(3),
      30,
      20,
      "Full-day community event"
    ));
    eventService.open(event.getId());

    VolunteerEventAssignment assignment = volunteerService.assign(
      volunteer.getId(),
      (int) event.getId(),
      skill.getId()
    );

    // Hours are 0 before check-in
    assertEquals(0.0, volunteerService.summary(volunteer.getId()).getTotalHours(),
      "Hours are 0 before volunteer checks in");

    // Retrieve registration and check in
    Optional<EventRegistration> regOpt = findRegistrationByVolunteerAndEvent(volunteer.getId(), event.getId());
    assertTrue(regOpt.isPresent());
    EventRegistration reg = regOpt.get();
    eventController.checkIn(reg.getId());

    // Hours should now be credited
    assertEquals(20.0, volunteerService.summary(volunteer.getId()).getTotalHours());
    assertEquals(20.0, volunteerService.getAssignment(assignment.getId()).getHours());

    // Registration should be checked in
    Optional<EventRegistration> refreshedOpt = findRegistrationByVolunteerAndEvent(volunteer.getId(), event.getId());
    assertTrue(refreshedOpt.isPresent());
    EventRegistration refreshed = refreshedOpt.get();
    assertTrue(refreshed.isCheckedIn(), "Checking in should mark registration as checked in");

    // Certificate should be printable with 20+ hours
    String certificate = volunteerService.certificate(volunteer.getId());
    assertTrue(certificate.contains("Mona Hassan"));
    assertTrue(certificate.contains("20.0"));
  }

  @Test
  void certificateIsRejectedWhenHoursBelowTwentyAfterCheckIn() throws Exception {
    Volunteer volunteer = saveVolunteer(
      new Volunteer("Ali Mostafa", "ali@example.com", "0100000002", true)
    );
    Skill skill = createSkillFor(volunteer, "Logistics Support");

    Event event = eventService.create(new EventRequest(
      "Half-Day Drive",
      1,
      LocalDate.now().plusDays(2),
      10,
      10,
      "Short event"
    ));
    eventService.open(event.getId());
    volunteerService.assign(volunteer.getId(), (int) event.getId(), skill.getId());

    // Check in to credit hours
    Optional<EventRegistration> regOpt = findRegistrationByVolunteerAndEvent(volunteer.getId(), event.getId());
    assertTrue(regOpt.isPresent());
    EventRegistration reg = regOpt.get();
    eventController.checkIn(reg.getId());

    // Hours should be 10.0
    assertEquals(10.0, volunteerService.summary(volunteer.getId()).getTotalHours());

    // Certificate should be rejected because below 20
    assertThrows(IllegalStateException.class, () -> volunteerService.certificate(volunteer.getId()));
  }

  @Test
  void assignmentRequiresAvailabilityAndMatchingSkill() throws Exception {
    Event event = eventService.create(new EventRequest(
      "Skills Workshop",
      1,
      LocalDate.now().plusDays(2),
      10,
      5,
      "Skills-based assignment"
    ));
    eventService.open(event.getId());

    Volunteer unavailable = saveVolunteer(
      new Volunteer("Busy Volunteer", "busy@example.com", "111", false)
    );
    Skill firstAid = createSkillFor(unavailable, "First Aid");
    IllegalStateException unavailableEx = assertThrows(IllegalStateException.class, () ->
      volunteerService.assign(unavailable.getId(), (int) event.getId(), firstAid.getId())
    );
    assertTrue(unavailableEx.getMessage().contains("not available"));

    Volunteer available = saveVolunteer(
      new Volunteer("Ready Volunteer", "ready@example.com", "222", true)
    );
    Skill untrained = volunteerService.createSkill("Untrained Skill");
    IllegalStateException skillEx = assertThrows(IllegalStateException.class, () ->
      volunteerService.assign(available.getId(), (int) event.getId(), untrained.getId())
    );
    assertTrue(skillEx.getMessage().contains("required skill"));
  }

  @Test
  void checkInCreditsOnlyTheCheckedInVolunteer() throws Exception {
    Event event = eventService.create(new EventRequest(
      "Team Day",
      1,
      LocalDate.now().plusDays(4),
      10,
      5,
      "Two volunteers"
    ));
    eventService.open(event.getId());

    Volunteer first = saveVolunteer(
      new Volunteer("First Volunteer", "first@example.com", "100", true)
    );
    Volunteer second = saveVolunteer(
      new Volunteer("Second Volunteer", "second@example.com", "200", true)
    );
    Skill skill = volunteerService.createSkill("Team Work");
    volunteerService.addSkill(first.getId(), skill.getId());
    volunteerService.addSkill(second.getId(), skill.getId());

    volunteerService.assign(first.getId(), (int) event.getId(), skill.getId());
    volunteerService.assign(second.getId(), (int) event.getId(), skill.getId());

    Optional<EventRegistration> firstRegOpt = findRegistrationByVolunteerAndEvent(first.getId(), event.getId());
    assertTrue(firstRegOpt.isPresent());
    EventRegistration firstReg = firstRegOpt.get();
    eventController.checkIn(firstReg.getId());

    assertEquals(5.0, volunteerService.summary(first.getId()).getTotalHours());
    assertEquals(0.0, volunteerService.summary(second.getId()).getTotalHours(),
      "Checking in one volunteer must not credit the others");
  }

  @Test
  void closedEventCannotBeReopened() throws Exception {
    Event event = eventService.create(new EventRequest(
      "Final Event",
      1,
      LocalDate.now().plusDays(1),
      10,
      5,
      "Closed events are final"
    ));
    eventService.open(event.getId());
    eventController.close(event.getId());

    // Closed events are final.
    EventException ex = assertThrows(EventException.class, () ->
      eventService.open(event.getId())
    );
    assertEquals(EventError.EVENT_CLOSED_FINAL, ex.error());
    assertEquals(Event.Status.CLOSED, eventService.getEvent(event.getId()).getStatus());
  }

  private Skill createSkillFor(Volunteer volunteer, String name) throws Exception {
    Skill skill = volunteerService.createSkill(name);
    volunteerService.addSkill(volunteer.getId(), skill.getId());
    return skill;
  }

  private Volunteer saveVolunteer(Volunteer volunteer) throws Exception {
    PreparedStatement ps = conn.prepareStatement(
      "INSERT INTO volunteers (name, email, phone, available) VALUES (?, ?, ?, ?)",
      new String[]{"id"});
    ps.setString(1, volunteer.getName());
    ps.setString(2, volunteer.getEmail());
    ps.setString(3, volunteer.getPhone());
    ps.setInt(4, volunteer.isAvailable() ? 1 : 0);
    ps.executeUpdate();
    ResultSet keys = ps.getGeneratedKeys();
    if (keys.next()) {
      volunteer.setId(keys.getInt(1));
    }
    keys.close();
    ps.close();
    return volunteer;
  }

  private long countRegistered(long eventId) throws SQLException {
    PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM event_registrations WHERE event_id=?");
    ps.setLong(1, eventId);
    ResultSet rs = ps.executeQuery();
    long count = 0;
    if (rs.next()) {
      count = rs.getLong(1);
    }
    rs.close();
    ps.close();
    return count;
  }

  private Optional<EventRegistration> findRegistrationByVolunteerAndEvent(int volunteerId, long eventId) throws SQLException {
    PreparedStatement ps = conn.prepareStatement(
      "SELECT * FROM event_registrations WHERE volunteer_id=? AND event_id=?");
    ps.setInt(1, volunteerId);
    ps.setLong(2, eventId);
    ResultSet rs = ps.executeQuery();
    Optional<EventRegistration> result = Optional.empty();
    if (rs.next()) {
      result = Optional.of(new EventRegistration(
        rs.getLong("id"),
        rs.getLong("event_id"),
        rs.getString("attendee_name"),
        rs.getString("attendee_email"),
        rs.getString("ticket_ref"),
        rs.getInt("checked_in") == 1,
        rs.getInt("volunteer_id"),
        rs.getInt("skill_id")
      ));
    }
    rs.close();
    ps.close();
    return result;
  }

  private void runSchema(Connection conn) throws Exception {
    String script;
    try (InputStream in = getClass().getResourceAsStream("/schema.sql")) {
      script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    for (String sql : script.replaceAll("(?m)--.*$", "").split(";")) {
      if (sql.isBlank()) continue;
      Statement st = conn.createStatement();
      try {
        st.execute(sql.trim());
      } finally {
        st.close();
      }
    }
  }
}
