package com.resala.volunteer;

public record VolunteerAssignment(long id, long volunteerId, long eventId, String task, int hours) {
}
