package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.auth.SessionManager;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.notification.Notifier;

import java.util.List;

// mvc controller: events, their life cycle and registrations
public class EventController implements EventActions {

    private final EventService events;
    private final Notifier notifier;
    private final SessionManager session;
    private final ModelSubject model;

    public EventController(EventService events, Notifier notifier, SessionManager session, ModelSubject model) {
        this.events = events;
        this.notifier = notifier;
        this.session = session;
        this.model = model;
    }

    @Override
    public List<Event> listEvents() {
        return events.listEvents();
    }

    @Override
    public List<Event> openEvents() {
        return events.listOpenEvents();
    }

    @Override
    public Event createEvent(EventRequest data) {
        Event created = events.createEvent(data);
        model.notifyObservers();
        return created;
    }

    @Override
    public void updateEvent(long id, EventRequest data) {
        events.updateEvent(id, data);
        model.notifyObservers();
    }

    @Override
    public void deleteEvent(long id) {
        events.deleteEvent(id);
        model.notifyObservers();
    }

    @Override
    public void openEvent(long id) {
        events.openEvent(id);
        model.notifyObservers();
    }

    @Override
    public void startEvent(long id) {
        events.startEvent(id);
        model.notifyObservers();
    }

    @Override
    public void completeEvent(long id) {
        events.completeEvent(id);
        model.notifyObservers();
    }

    @Override
    public void sendReminder(long id) {
        events.sendReminder(id);
        model.notifyObservers();
    }

    @Override
    public EventRegistration registerForEvent(long eventId) {
        EventRegistration registration = events.register(eventId, session.getCurrentUser().getId());
        model.notifyObservers();
        return registration;
    }

    @Override
    public List<EventRegistration> myRegistrations() {
        return events.registrationsOfUser(session.getCurrentUser().getId());
    }

    @Override
    public void cancelRegistration(long registrationId) {
        EventRegistration reg = events.getRegistration(registrationId);
        Event event = events.getEvent(reg.eventId());
        events.cancelRegistration(registrationId);
        notifier.send(reg.userId(), "[" + event.getTitle() + "] Your registration was cancelled.");
        model.notifyObservers();
    }

    @Override
    public List<EventRegistration> registrationsFor(long eventId) {
        return events.registrationsFor(eventId);
    }

    @Override
    public void markAttended(long registrationId) {
        events.markAttended(registrationId);
        model.notifyObservers();
    }

    @Override
    public List<EventType> eventTypes() {
        return events.listEventTypes();
    }
}
