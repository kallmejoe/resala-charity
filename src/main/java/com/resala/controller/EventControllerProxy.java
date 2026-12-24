package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.auth.SessionManager;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;

import java.util.List;

// protection proxy: checks who is logged in, then calls the real controller
public class EventControllerProxy implements EventActions {

    private final EventActions real;
    private final SessionManager session;

    public EventControllerProxy(EventActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public List<Event> listEvents() {
        session.requireLogin();
        return real.listEvents();
    }

    @Override
    public List<Event> openEvents() {
        session.requireLogin();
        return real.openEvents();
    }

    @Override
    public Event createEvent(EventRequest data) {
        session.requireAdmin();
        return real.createEvent(data);
    }

    @Override
    public void updateEvent(long id, EventRequest data) {
        session.requireAdmin();
        real.updateEvent(id, data);
    }

    @Override
    public void deleteEvent(long id) {
        session.requireAdmin();
        real.deleteEvent(id);
    }

    @Override
    public void openEvent(long id) {
        session.requireAdmin();
        real.openEvent(id);
    }

    @Override
    public void startEvent(long id) {
        session.requireAdmin();
        real.startEvent(id);
    }

    @Override
    public void completeEvent(long id) {
        session.requireAdmin();
        real.completeEvent(id);
    }

    @Override
    public void sendReminder(long id) {
        session.requireAdmin();
        real.sendReminder(id);
    }

    @Override
    public EventRegistration registerForEvent(long eventId) {
        session.requireLogin();
        return real.registerForEvent(eventId);
    }

    @Override
    public List<EventRegistration> myRegistrations() {
        session.requireLogin();
        return real.myRegistrations();
    }

    @Override
    public void cancelRegistration(long registrationId) {
        requireOwnRegistration(registrationId);
        real.cancelRegistration(registrationId);
    }

    @Override
    public List<EventRegistration> registrationsFor(long eventId) {
        session.requireAdmin();
        return real.registrationsFor(eventId);
    }

    @Override
    public void markAttended(long registrationId) {
        session.requireAdmin();
        real.markAttended(registrationId);
    }

    @Override
    public List<EventType> eventTypes() {
        session.requireLogin();
        return real.eventTypes();
    }

    // a user can cancel their own ticket, an admin can cancel any
    private void requireOwnRegistration(long registrationId) {
        session.requireLogin();
        if (session.isAdmin()) {
            return;
        }
        for (EventRegistration r : real.myRegistrations()) {
            if (r.id() == registrationId) {
                return;
            }
        }
        throw new IllegalStateException("You can only cancel your own registration.");
    }
}
