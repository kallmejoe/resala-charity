package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.auth.SessionManager;
import com.resala.auth.User;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.notification.Notifier;

import java.util.List;
import java.util.Map;

// mvc controller: events, their life cycle and registrations
public class EventController implements Controller {

    public static final List<String> ACTIONS = List.of("listEvents", "openEvents", "createEvent", "updateEvent",
        "deleteEvent", "openEvent", "startEvent", "completeEvent", "sendReminder", "registerForEvent",
        "myRegistrations", "cancelRegistration", "registrationsFor", "markAttended", "eventTypes");
    public static final List<String> ADMIN_ONLY = List.of("createEvent", "updateEvent", "deleteEvent", "openEvent",
        "startEvent", "completeEvent", "sendReminder", "registrationsFor", "markAttended");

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
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "listEvents":
                return events.listEvents();
            case "openEvents":
                return events.listOpenEvents();
            case "createEvent":
                Event created = events.createEvent(eventRequest(in));
                model.notifyObservers();
                return created;
            case "updateEvent":
                events.updateEvent(Input.lng(in, "id"), eventRequest(in));
                model.notifyObservers();
                return null;
            case "deleteEvent":
                events.deleteEvent(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "openEvent":
                events.openEvent(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "startEvent":
                events.startEvent(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "completeEvent":
                events.completeEvent(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "sendReminder":
                events.sendReminder(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "registerForEvent":
                EventRegistration registration = events.register(Input.lng(in, "eventId"), session.getCurrentUser().getId());
                model.notifyObservers();
                return registration;
            case "myRegistrations":
                return events.registrationsOfUser(session.getCurrentUser().getId());
            case "cancelRegistration":
                cancelRegistration(Input.lng(in, "registrationId"));
                model.notifyObservers();
                return null;
            case "registrationsFor":
                return events.registrationsFor(Input.lng(in, "eventId"));
            case "markAttended":
                events.markAttended(Input.lng(in, "registrationId"));
                model.notifyObservers();
                return null;
            case "eventTypes":
                return events.listEventTypes();
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    // a user can cancel their own ticket, an admin can cancel any
    private void cancelRegistration(long registrationId) {
        User me = session.getCurrentUser();
        EventRegistration reg = events.getRegistration(registrationId);
        if (!session.isAdmin() && reg.userId() != me.getId()) {
            throw new IllegalStateException("You can only cancel your own registration.");
        }
        Event event = events.getEvent(reg.eventId());
        events.cancelRegistration(registrationId);
        notifier.send(reg.userId(), "[" + event.getTitle() + "] Your registration was cancelled.");
    }

    // the type comes as a picked item or as an id
    private static EventRequest eventRequest(Map<String, Object> in) {
        Object type = in.get("type");
        long typeId;
        if (type instanceof EventType) {
            typeId = ((EventType) type).id();
        } else {
            typeId = Input.lng(in, "typeId");
        }
        return new EventRequest(Input.str(in, "title"), Input.date(in, "date"), Input.str(in, "location"),
            Input.integer(in, "capacity"), typeId);
    }
}
