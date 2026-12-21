package com.resala.event;

import com.resala.admin.EventType;

import java.time.LocalDate;

/**
 * STATE context (like Head First's GumballMachine): holds one object per state plus the current one,
 * and delegates open / start / complete / register to the current state.
 */
public class Event {

    /** The four lifecycle names, shared by the state objects, the services and the screens. */
    public static final String PLANNED = "PLANNED";
    public static final String OPEN = "OPEN";
    public static final String ONGOING = "ONGOING";
    public static final String COMPLETED = "COMPLETED";

    private long id;
    private String title;
    private LocalDate date;
    private String location;
    private int capacity;
    private EventType type;

    private final EventState plannedState;
    private final EventState openState;
    private final EventState ongoingState;
    private final EventState completedState;
    private EventState state;

    public Event(long id, String title, LocalDate date, String location, int capacity, EventType type, String status) {
        this.id = id;
        this.title = title;
        this.date = date;
        this.location = location;
        this.capacity = capacity;
        this.type = type;
        this.plannedState = new PlannedState(this);
        this.openState = new OpenState(this);
        this.ongoingState = new OngoingState(this);
        this.completedState = new CompletedState(this);
        this.state = stateNamed(status);
    }

    public void open() {
        state.open();
    }

    public void start() {
        state.start();
    }

    public void complete() {
        state.complete();
    }

    public void register(long userId) {
        state.register(userId);
    }

    public void setState(EventState s) {
        this.state = s;
    }

    public EventState getPlannedState() { return plannedState; }
    public EventState getOpenState() { return openState; }
    public EventState getOngoingState() { return ongoingState; }
    public EventState getCompletedState() { return completedState; }

    /** Current state name, e.g. OPEN. */
    public String getStatus() {
        return state.getName();
    }

    private EventState stateNamed(String status) {
        if (status == null) {
            return plannedState;
        }
        switch (status) {
            case OPEN:
                return openState;
            case ONGOING:
                return ongoingState;
            case COMPLETED:
                return completedState;
            default:
                return plannedState;
        }
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public EventType getType() { return type; }
    public void setType(EventType type) { this.type = type; }

    @Override
    public String toString() {
        return title + " on " + date + " [" + getStatus() + "]";
    }
}
