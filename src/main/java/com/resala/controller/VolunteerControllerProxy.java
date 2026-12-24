package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.auth.SessionManager;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;

import java.util.List;

// protection proxy: checks who is logged in, then calls the real controller
public class VolunteerControllerProxy implements VolunteerActions {

    private final VolunteerActions real;
    private final SessionManager session;

    public VolunteerControllerProxy(VolunteerActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public List<Volunteer> listVolunteers() {
        session.requireAdmin();
        return real.listVolunteers();
    }

    @Override
    public Volunteer addVolunteer(Volunteer data) {
        session.requireAdmin();
        return real.addVolunteer(data);
    }

    @Override
    public void updateVolunteer(long id, Volunteer data) {
        session.requireAdmin();
        real.updateVolunteer(id, data);
    }

    @Override
    public void deleteVolunteer(long id) {
        session.requireAdmin();
        real.deleteVolunteer(id);
    }

    @Override
    public VolunteerAssignment assignVolunteer(long volunteerId, long eventId, String task) {
        session.requireAdmin();
        return real.assignVolunteer(volunteerId, eventId, task);
    }

    @Override
    public List<VolunteerAssignment> assignmentsOf(long volunteerId) {
        requireOwnVolunteer(volunteerId);
        return real.assignmentsOf(volunteerId);
    }

    @Override
    public List<VolunteerAssignment> assignmentsFor(long eventId) {
        session.requireAdmin();
        return real.assignmentsFor(eventId);
    }

    @Override
    public void logHours(long assignmentId, int hours) {
        session.requireAdmin();
        real.logHours(assignmentId, hours);
    }

    @Override
    public Certificate certificate(long volunteerId) {
        requireOwnVolunteer(volunteerId);
        return real.certificate(volunteerId);
    }

    @Override
    public Volunteer myVolunteer() {
        session.requireLogin();
        return real.myVolunteer();
    }

    @Override
    public Volunteer becomeVolunteer(String name, String phone, List<Skill> skills, List<EventType> preferences) {
        session.requireLogin();
        return real.becomeVolunteer(name, phone, skills, preferences);
    }

    @Override
    public Volunteer updateMyVolunteer(String name, String phone, boolean available, List<Skill> skills,
        List<EventType> preferences) {
        session.requireLogin();
        return real.updateMyVolunteer(name, phone, available, skills, preferences);
    }

    @Override
    public VolunteerAssignment volunteerForEvent(long eventId, String task) {
        session.requireLogin();
        return real.volunteerForEvent(eventId, task);
    }

    @Override
    public List<Skill> skills() {
        session.requireLogin();
        return real.skills();
    }

    @Override
    public String undoVolunteers() {
        session.requireAdmin();
        return real.undoVolunteers();
    }

    @Override
    public String nextVolunteerUndo() {
        session.requireAdmin();
        return real.nextVolunteerUndo();
    }

    // a user can only see their own volunteer profile, an admin can see any
    private void requireOwnVolunteer(long volunteerId) {
        session.requireLogin();
        if (session.isAdmin()) {
            return;
        }
        Volunteer me = real.myVolunteer();
        if (me == null || me.getId() != volunteerId) {
            throw new IllegalStateException("You can only see your own volunteer profile.");
        }
    }
}
