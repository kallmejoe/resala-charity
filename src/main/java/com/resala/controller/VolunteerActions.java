package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;

import java.util.List;

// volunteers, assignments, hours and certificates
// the real controller and its proxy both have these methods
public interface VolunteerActions {

    List<Volunteer> listVolunteers();

    Volunteer addVolunteer(Volunteer data);

    void updateVolunteer(long id, Volunteer data);

    void deleteVolunteer(long id);

    VolunteerAssignment assignVolunteer(long volunteerId, long eventId, String task);

    List<VolunteerAssignment> assignmentsOf(long volunteerId);

    List<VolunteerAssignment> assignmentsFor(long eventId);

    void logHours(long assignmentId, int hours);

    Certificate certificate(long volunteerId);

    Volunteer myVolunteer();

    Volunteer becomeVolunteer(String name, String phone, List<Skill> skills, List<EventType> preferences);

    Volunteer updateMyVolunteer(String name, String phone, boolean available, List<Skill> skills,
        List<EventType> preferences);

    VolunteerAssignment volunteerForEvent(long eventId, String task);

    List<Skill> skills();

    String undoVolunteers();

    String nextVolunteerUndo();
}
