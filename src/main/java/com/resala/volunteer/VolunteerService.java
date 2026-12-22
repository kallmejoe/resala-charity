package com.resala.volunteer;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.core.Db;
import com.resala.event.Event;
import com.resala.event.EventService;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class VolunteerService {

    private final Connection conn;
    private final EventService events;

    public VolunteerService(Connection conn, EventService events) {
        this.conn = conn;
        this.events = events;
    }

    public Volunteer addVolunteer(Volunteer data) {
        requireName(data.getName());
        long id = Db.insert(conn, "INSERT INTO volunteers (user_id, name, phone, available) VALUES (?, ?, ?, ?)",
            data.getUserId() > 0 ? data.getUserId() : null, data.getName().trim(), data.getPhone(), data.isAvailable());
        data.setId(id);
        saveSkillsAndPreferences(id, data);
        return getVolunteer(id);
    }

    // a member signs up as a volunteer once
    public Volunteer becomeVolunteer(long userId, String name, String phone, List<Skill> skills, List<EventType> preferences) {
        if (volunteerForUser(userId).isPresent()) {
            throw new IllegalStateException("You are already a volunteer.");
        }
        Volunteer v = new Volunteer(0, userId, name, phone, true);
        v.setSkills(skills);
        v.setPreferredTypes(preferences);
        return addVolunteer(v);
    }

    public void updateVolunteer(long id, Volunteer data) {
        requireName(data.getName());
        getVolunteer(id);
        Db.update(conn, "UPDATE volunteers SET name = ?, phone = ?, available = ? WHERE id = ?",
            data.getName().trim(), data.getPhone(), data.isAvailable(), id);
        saveSkillsAndPreferences(id, data);
    }

    // not allowed if they have hours
    public void deleteVolunteer(long id) {
        if (Db.count(conn, "SELECT COUNT(*) FROM volunteer_assignments WHERE volunteer_id = ? AND hours > 0", id) > 0) {
            throw new IllegalStateException("This volunteer has logged hours, so they cannot be deleted.");
        }
        if (Db.update(conn, "DELETE FROM volunteers WHERE id = ?", id) == 0) {
            throw new IllegalArgumentException("Volunteer #" + id + " not found.");
        }
    }

    public VolunteerAssignment assign(long volId, long eventId, String task) {
        Volunteer volunteer = getVolunteer(volId);
        Event event = events.getEvent(eventId);
        if (Event.COMPLETED.equals(event.getStatus())) {
            throw new IllegalStateException("The event is already completed.");
        }
        if (!volunteer.isQualifiedFor(event)) {
            throw new IllegalStateException(volunteer.getName() + " is not available or not qualified for " + event.getTitle() + ".");
        }
        if (findAssignment(volId, eventId).isPresent()) {
            throw new IllegalStateException(volunteer.getName() + " is already assigned to this event.");
        }
        String cleanTask = task == null || task.isBlank() ? "General help" : task.trim();
        long id = Db.insert(conn, "INSERT INTO volunteer_assignments (volunteer_id, event_id, task) VALUES (?, ?, ?)",
            volId, eventId, cleanTask);
        return new VolunteerAssignment(id, volId, eventId, cleanTask, 0);
    }

    // a member can only join events that are open
    public VolunteerAssignment volunteerForEvent(long volId, long eventId, String task) {
        if (!Event.OPEN.equals(events.getEvent(eventId).getStatus())) {
            throw new IllegalStateException("You can only volunteer for open events.");
        }
        return assign(volId, eventId, task);
    }

    public void unassign(long assignmentId) {
        if (getAssignment(assignmentId).hours() > 0) {
            throw new IllegalStateException("Hours were already logged for this assignment, so it cannot be removed.");
        }
        Db.update(conn, "DELETE FROM volunteer_assignments WHERE id = ?", assignmentId);
    }

    // only after the event started
    public void logHours(long assignmentId, int hours) {
        if (hours <= 0) {
            throw new IllegalArgumentException("Hours must be more than zero.");
        }
        VolunteerAssignment a = getAssignment(assignmentId);
        String status = events.getEvent(a.eventId()).getStatus();
        if (!Event.ONGOING.equals(status) && !Event.COMPLETED.equals(status)) {
            throw new IllegalStateException("Hours can be logged once the event has started.");
        }
        Db.update(conn, "UPDATE volunteer_assignments SET hours = hours + ? WHERE id = ?", hours, assignmentId);
    }

    public Certificate getCertificate(long volId) {
        int hours = getVolunteer(volId).getTotalHours();
        if (hours < Certificate.REQUIRED_HOURS) {
            throw new IllegalStateException("Needs " + (Certificate.REQUIRED_HOURS - hours)
                + " more hour(s) to earn a certificate (" + hours + "/" + Certificate.REQUIRED_HOURS + ").");
        }
        return new Certificate(volId, hours, LocalDate.now());
    }

    public Volunteer getVolunteer(long id) {
        Volunteer v = Db.one(conn, "SELECT id, user_id, name, phone, available FROM volunteers WHERE id = ?",
                VolunteerService::volunteer, id)
            .orElseThrow(() -> new IllegalArgumentException("Volunteer #" + id + " not found."));
        v.setSkills(Db.list(conn, "SELECT s.id, s.name FROM skills s JOIN volunteer_skills vs ON vs.skill_id = s.id WHERE vs.volunteer_id = ?",
            rs -> new Skill(rs.getLong(1), rs.getString(2)), id));
        v.setPreferredTypes(Db.list(conn, "SELECT t.id, t.name FROM event_types t JOIN volunteer_preferences p ON p.event_type_id = t.id WHERE p.volunteer_id = ?",
            rs -> new EventType(rs.getLong(1), rs.getString(2)), id));
        v.setTotalHours((int) Db.count(conn, "SELECT COALESCE(SUM(hours), 0) FROM volunteer_assignments WHERE volunteer_id = ?", id));
        return v;
    }

    public List<Volunteer> listVolunteers() {
        List<Volunteer> result = new ArrayList<>();
        for (long id : Db.list(conn, "SELECT id FROM volunteers ORDER BY name", rs -> rs.getLong(1))) {
            result.add(getVolunteer(id));
        }
        return result;
    }

    public Optional<Volunteer> volunteerForUser(long userId) {
        return Db.one(conn, "SELECT id FROM volunteers WHERE user_id = ?", rs -> rs.getLong(1), userId).map(this::getVolunteer);
    }

    public List<VolunteerAssignment> assignmentsOf(long volId) {
        return Db.list(conn, SELECT_ASSIGNMENT + " WHERE volunteer_id = ? ORDER BY id", VolunteerService::assignment, volId);
    }

    public List<VolunteerAssignment> assignmentsFor(long eventId) {
        return Db.list(conn, SELECT_ASSIGNMENT + " WHERE event_id = ? ORDER BY id", VolunteerService::assignment, eventId);
    }

    public Optional<VolunteerAssignment> findAssignment(long volId, long eventId) {
        return Db.one(conn, SELECT_ASSIGNMENT + " WHERE volunteer_id = ? AND event_id = ?", VolunteerService::assignment, volId, eventId);
    }

    public VolunteerAssignment getAssignment(long id) {
        return Db.one(conn, SELECT_ASSIGNMENT + " WHERE id = ?", VolunteerService::assignment, id)
            .orElseThrow(() -> new IllegalArgumentException("Assignment #" + id + " not found."));
    }

    public List<Skill> listSkills() {
        return Db.list(conn, "SELECT id, name FROM skills ORDER BY name", rs -> new Skill(rs.getLong(1), rs.getString(2)));
    }

    private static final String SELECT_ASSIGNMENT = "SELECT id, volunteer_id, event_id, task, hours FROM volunteer_assignments";

    private void saveSkillsAndPreferences(long id, Volunteer data) {
        Db.update(conn, "DELETE FROM volunteer_skills WHERE volunteer_id = ?", id);
        for (Skill s : data.getSkills()) {
            Db.update(conn, "INSERT OR IGNORE INTO volunteer_skills (volunteer_id, skill_id) VALUES (?, ?)", id, s.id());
        }
        Db.update(conn, "DELETE FROM volunteer_preferences WHERE volunteer_id = ?", id);
        for (EventType t : data.getPreferredTypes()) {
            Db.update(conn, "INSERT OR IGNORE INTO volunteer_preferences (volunteer_id, event_type_id) VALUES (?, ?)", id, t.id());
        }
    }

    private static Volunteer volunteer(ResultSet rs) throws SQLException {
        return new Volunteer(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getInt(5) == 1);
    }

    private static VolunteerAssignment assignment(ResultSet rs) throws SQLException {
        return new VolunteerAssignment(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4), rs.getInt(5));
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required.");
        }
    }
}
