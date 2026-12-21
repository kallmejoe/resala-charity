package com.resala.volunteer;

/** A volunteer assigned to an event to do a task, and the hours they logged there. */
public record VolunteerAssignment(long id, long volunteerId, long eventId, String task, int hours) {
}
