package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.auth.SessionManager;
import com.resala.command.AssignVolunteerCommand;
import com.resala.command.CommandManager;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import com.resala.volunteer.VolunteerService;

import java.util.List;

// mvc controller: volunteers, assignments, hours and certificates
public class VolunteerController implements VolunteerActions {

    private final VolunteerService volunteers;
    // command pattern: this page has its own undo list
    private final CommandManager commands;
    private final SessionManager session;
    private final ModelSubject model;

    public VolunteerController(VolunteerService volunteers, CommandManager commands, SessionManager session, ModelSubject model) {
        this.volunteers = volunteers;
        this.commands = commands;
        this.session = session;
        this.model = model;
    }

    @Override
    public List<Volunteer> listVolunteers() {
        return volunteers.listVolunteers();
    }

    @Override
    public Volunteer addVolunteer(Volunteer data) {
        Volunteer added = volunteers.addVolunteer(data);
        model.notifyObservers();
        return added;
    }

    @Override
    public void updateVolunteer(long id, Volunteer data) {
        volunteers.updateVolunteer(id, data);
        model.notifyObservers();
    }

    @Override
    public void deleteVolunteer(long id) {
        volunteers.deleteVolunteer(id);
        model.notifyObservers();
    }

    @Override
    public VolunteerAssignment assignVolunteer(long volunteerId, long eventId, String task) {
        AssignVolunteerCommand cmd = new AssignVolunteerCommand(volunteers, volunteerId, eventId, task);
        commands.run(cmd);
        model.notifyObservers();
        return cmd.getAssignment();
    }

    @Override
    public List<VolunteerAssignment> assignmentsOf(long volunteerId) {
        return volunteers.assignmentsOf(volunteerId);
    }

    @Override
    public List<VolunteerAssignment> assignmentsFor(long eventId) {
        return volunteers.assignmentsFor(eventId);
    }

    @Override
    public void logHours(long assignmentId, int hours) {
        volunteers.logHours(assignmentId, hours);
        model.notifyObservers();
    }

    @Override
    public Certificate certificate(long volunteerId) {
        return volunteers.getCertificate(volunteerId);
    }

    @Override
    public Volunteer myVolunteer() {
        return volunteers.volunteerForUser(session.getCurrentUser().getId());
    }

    @Override
    public Volunteer becomeVolunteer(String name, String phone, List<Skill> skills, List<EventType> preferences) {
        Volunteer joined = volunteers.becomeVolunteer(session.getCurrentUser().getId(), name, phone, skills, preferences);
        model.notifyObservers();
        return joined;
    }

    @Override
    public Volunteer updateMyVolunteer(String name, String phone, boolean available, List<Skill> skills,
                                       List<EventType> preferences) {
        Volunteer existing = requireMyVolunteer();
        Volunteer changed = new Volunteer(existing.getId(), existing.getUserId(), name, phone, available);
        changed.setSkills(skills);
        changed.setPreferredTypes(preferences);
        volunteers.updateVolunteer(existing.getId(), changed);
        model.notifyObservers();
        return volunteers.getVolunteer(existing.getId());
    }

    @Override
    public VolunteerAssignment volunteerForEvent(long eventId, String task) {
        VolunteerAssignment assignment = volunteers.volunteerForEvent(requireMyVolunteer().getId(), eventId, task);
        model.notifyObservers();
        return assignment;
    }

    @Override
    public List<Skill> skills() {
        return volunteers.listSkills();
    }

    @Override
    public String undoVolunteers() {
        String undone = commands.undo();
        model.notifyObservers();
        return undone;
    }

    @Override
    public String nextVolunteerUndo() {
        return commands.peek();
    }

    private Volunteer requireMyVolunteer() {
        Volunteer me = myVolunteer();
        if (me == null) {
            throw new IllegalStateException("Please register as a volunteer first.");
        }
        return me;
    }
}
