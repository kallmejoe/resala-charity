package com.resala.controller;

import com.resala.auth.SecurityContext;
import com.resala.auth.User;
import com.resala.event.EventRegistration;
import com.resala.model.Event;
import com.resala.model.Skill;
import com.resala.model.Volunteer;
import com.resala.model.VolunteerEventAssignment;
import com.resala.volunteer.VolunteerService;
import com.resala.volunteer.helpers.VolunteerSummary;
import java.util.List;
import java.util.Optional;

public class VolunteerController {

  private final VolunteerService service;

  public VolunteerController(VolunteerService service) {
    this.service = service;
  }

  public Volunteer create(Volunteer request) {
    SecurityContext.getInstance().requireAdmin();
    return service.create(request);
  }

  public Volunteer update(int id, Volunteer request) {
    SecurityContext.getInstance().requireAdmin();
    return service.update(id, request);
  }

  public void delete(int id) {
    SecurityContext.getInstance().requireAdmin();
    service.delete(id);
  }

  public void setAvailability(int id, boolean available) {
    SecurityContext.getInstance().requireAdmin();
    service.setAvailability(id, available);
  }

  public List<Volunteer> listVolunteers() {
    SecurityContext.getInstance().requireAdmin();
    return service.listVolunteers();
  }

  public Volunteer getVolunteer(int id) {
    SecurityContext.getInstance().requireAdmin();
    return service.getVolunteer(id);
  }

  public List<Skill> listSkills() {
    SecurityContext.getInstance().requireAuthenticated();
    return service.listSkills();
  }

  public Skill getSkill(int skillId) {
    SecurityContext.getInstance().requireAdmin();
    return service.getSkill(skillId);
  }

  public Skill createSkill(String name) {
    SecurityContext.getInstance().requireAdmin();
    return service.createSkill(name);
  }

  public Skill renameSkill(int skillId, String newName) {
    SecurityContext.getInstance().requireAdmin();
    return service.renameSkill(skillId, newName);
  }

  public void deleteSkill(int skillId) {
    SecurityContext.getInstance().requireAdmin();
    service.deleteSkill(skillId);
  }

  public List<Skill> getVolunteerSkills(int volunteerId) {
    SecurityContext.getInstance().requireAdmin();
    return service.getVolunteerSkills(volunteerId);
  }

  public void addSkill(int volunteerId, int skillId) {
    SecurityContext.getInstance().requireAdmin();
    service.addSkill(volunteerId, skillId);
  }

  public void removeSkill(int volunteerId, int skillId) {
    SecurityContext.getInstance().requireAdmin();
    service.removeSkill(volunteerId, skillId);
  }

  public List<Volunteer> searchBySkill(int skillId) {
    SecurityContext.getInstance().requireAdmin();
    return service.searchBySkill(skillId);
  }

  public List<Event> listEvents() {
    SecurityContext.getInstance().requireAdmin();
    return service.listEvents();
  }

  public List<Event> listOpenEvents() {
    SecurityContext.getInstance().requireAuthenticated();
    return service.listOpenEvents();
  }

  public VolunteerEventAssignment assign(int volunteerId, int eventId, int skillId) {
    SecurityContext.getInstance().requireAdmin();
    return service.assign(volunteerId, eventId, skillId);
  }

  public Optional<EventRegistration> getEventRegistration(int volunteerId, long eventId) {
    SecurityContext.getInstance().requireAdmin();
    return service.getEventRegistration(volunteerId, eventId);
  }

  public List<VolunteerEventAssignment> listAssignments(int volunteerId) {
    SecurityContext.getInstance().requireAdmin();
    return service.listAssignments(volunteerId);
  }

  public VolunteerSummary summary(int volunteerId) {
    SecurityContext.getInstance().requireAdmin();
    return service.summary(volunteerId);
  }

  public String certificate(int volunteerId) {
    SecurityContext.getInstance().requireAdmin();
    return service.certificate(volunteerId);
  }

  public Volunteer submitMyVolunteerApplication(String name, String phone, int skillId, Integer eventId) {
    SecurityContext.getInstance().requireAuthenticated();
    User current = SecurityContext.getInstance().getCurrentUser();
    String email = current.getEmail();

    Volunteer volunteer = service.findByEmail(email)
        .map(existing -> service.update(
            existing.getId(),
            new Volunteer(name, email, phone, true)
        ))
        .orElseGet(() -> service.create(new Volunteer(name, email, phone, true)));

    service.addSkill(volunteer.getId(), skillId);
    if (eventId != null) {
      service.assign(volunteer.getId(), eventId, skillId);
    }
    return volunteer;
  }

  public Optional<Volunteer> getMyVolunteerProfile() {
    SecurityContext.getInstance().requireAuthenticated();
    User current = SecurityContext.getInstance().getCurrentUser();
    return service.findByEmail(current.getEmail());
  }

  public List<Skill> getMyVolunteerSkills() {
    SecurityContext.getInstance().requireAuthenticated();
    User current = SecurityContext.getInstance().getCurrentUser();
    return service.findByEmail(current.getEmail())
        .map(v -> service.getVolunteerSkills(v.getId()))
        .orElse(List.of());
  }

  public List<VolunteerEventAssignment> getMyVolunteeringHistory() {
    SecurityContext.getInstance().requireAuthenticated();
    User current = SecurityContext.getInstance().getCurrentUser();
    return service.findByEmail(current.getEmail())
        .map(v -> service.listAssignments(v.getId()))
        .orElse(List.of());
  }

  public Optional<EventRegistration> getMyEventRegistration(long eventId) {
    SecurityContext.getInstance().requireAuthenticated();
    User current = SecurityContext.getInstance().getCurrentUser();
    return service.findByEmail(current.getEmail())
        .flatMap(v -> service.getEventRegistration(v.getId(), eventId));
  }
}
