package com.resala.controller;

import com.resala.auth.SecurityContext;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.event.EventTypeService;
import com.resala.model.Event;
import com.resala.model.EventType;
import com.resala.volunteer.VolunteerService;
import java.util.List;

public class EventController {

  private final EventService     service;
  private final EventTypeService eventTypeService;
  private final VolunteerService volunteerService;

  public EventController(
      EventService service,
      EventTypeService eventTypeService,
      VolunteerService volunteerService) {
    this.service          = service;
    this.eventTypeService = eventTypeService;
    this.volunteerService = volunteerService;
  }

  public Event create(EventRequest request) {
    SecurityContext.getInstance().requireAdmin();
    return service.create(request);
  }

  public Event update(long id, EventRequest request) {
    SecurityContext.getInstance().requireAdmin();
    return service.update(id, request);
  }

  public void delete(long id) {
    SecurityContext.getInstance().requireAdmin();
    service.delete(id);
  }

  public Event open(long id) {
    SecurityContext.getInstance().requireAdmin();
    return service.open(id);
  }

  public Event close(long id) {
    SecurityContext.getInstance().requireAdmin();
    return service.close(id);
  }

  public List<Event> listEvents() {
    SecurityContext.getInstance().requireAuthenticated();
    return service.findAll();
  }

  public Event getEvent(long id) {
    SecurityContext.getInstance().requireAuthenticated();
    return service.getEvent(id);
  }

  public EventRegistration register(long eventId, String name, String email) {
    SecurityContext.getInstance().requireAuthenticated();
    return service.register(eventId, name, email);
  }

  public void checkIn(long registrationId) {
    SecurityContext.getInstance().requireAdmin();
    service.checkIn(registrationId);
    EventRegistration reg = service.getRegistration(registrationId);
    if (reg.isVolunteer()) {
      Event event = service.getEvent(reg.getEventId());
      volunteerService.creditVolunteerHours(event, reg.getVolunteerId());
    }
  }

  public String attendanceReport(long eventId) {
    SecurityContext.getInstance().requireAdmin();
    return service.attendanceReport(eventId);
  }

  public void sendReminder(long eventId) {
    SecurityContext.getInstance().requireAdmin();
    service.sendReminder(eventId);
  }

  public List<EventRegistration> getRegistrations(long eventId) {
    SecurityContext.getInstance().requireAdmin();
    return service.getRegistrations(eventId);
  }

  public List<EventType> listEventTypes() {
    SecurityContext.getInstance().requireAuthenticated();
    return eventTypeService.findAll();
  }

  public EventType getEventType(int id) {
    SecurityContext.getInstance().requireAuthenticated();
    return eventTypeService.getById(id);
  }

  public EventType createEventType(String name) {
    SecurityContext.getInstance().requireAdmin();
    return eventTypeService.create(name);
  }

  public EventType renameEventType(int id, String newName) {
    SecurityContext.getInstance().requireAdmin();
    return eventTypeService.rename(id, newName);
  }

  public void deleteEventType(int id) {
    SecurityContext.getInstance().requireAdmin();
    eventTypeService.delete(id);
  }
}
