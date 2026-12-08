package com.resala.volunteer;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.event.Event;

import java.util.ArrayList;
import java.util.List;

/** A volunteer: skills, the event types they prefer, availability, and hours given so far. */
public class Volunteer {

    private long id;
    private long userId;
    private String name;
    private String phone;
    private List<Skill> skills = new ArrayList<>();
    private List<EventType> preferredTypes = new ArrayList<>();
    private boolean available;
    private int totalHours;

    public Volunteer(long id, long userId, String name, String phone, boolean available) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.phone = phone;
        this.available = available;
    }

    /**
     * Client requirement CR2: only assign a volunteer who is available, has at least one skill,
     * and (if they told us their preferences) likes this kind of event.
     */
    public boolean isQualifiedFor(Event e) {
        if (!available || skills.isEmpty()) {
            return false;
        }
        if (preferredTypes.isEmpty() || e.getType() == null) {
            return true;
        }
        return preferredTypes.stream().anyMatch(t -> t.id() == e.getType().id());
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public List<Skill> getSkills() { return skills; }
    public void setSkills(List<Skill> skills) { this.skills = new ArrayList<>(skills); }
    public List<EventType> getPreferredTypes() { return preferredTypes; }
    public void setPreferredTypes(List<EventType> types) { this.preferredTypes = new ArrayList<>(types); }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
    public int getTotalHours() { return totalHours; }
    public void setTotalHours(int totalHours) { this.totalHours = totalHours; }

    @Override
    public String toString() {
        return name + " (#" + id + ", " + totalHours + " h)";
    }
}
