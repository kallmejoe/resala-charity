package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;

import java.util.List;

// events, their life cycle and registrations
// the real controller and its proxy both have these methods
public interface EventActions {

    List<Event> listEvents();

    List<Event> openEvents();

    Event createEvent(EventRequest data);

    void updateEvent(long id, EventRequest data);

    void deleteEvent(long id);

    void openEvent(long id);

    void startEvent(long id);

    void completeEvent(long id);

    void sendReminder(long id);

    EventRegistration registerForEvent(long eventId);

    List<EventRegistration> myRegistrations();

    void cancelRegistration(long registrationId);

    List<EventRegistration> registrationsFor(long eventId);

    void markAttended(long registrationId);

    List<EventType> eventTypes();
}
