package com.resala.command;

import com.resala.volunteer.VolunteerAssignment;
import com.resala.volunteer.VolunteerService;

/** Assigns a volunteer to an event; undo takes the assignment back. */
public class AssignVolunteerCommand implements Command {

    private final VolunteerService receiver;
    private final long volunteerId;
    private final long eventId;
    private final String task;
    private VolunteerAssignment assignment;

    public AssignVolunteerCommand(VolunteerService receiver, long volunteerId, long eventId, String task) {
        this.receiver = receiver;
        this.volunteerId = volunteerId;
        this.eventId = eventId;
        this.task = task;
    }

    @Override
    public void execute() {
        assignment = receiver.assign(volunteerId, eventId, task);
    }

    @Override
    public void undo() {
        receiver.unassign(assignment.id());
    }

    @Override
    public String describe() {
        return "assign volunteer #" + volunteerId + " to event #" + eventId;
    }

    @Override
    public String scope() {
        return "VOLUNTEERS";
    }

    public VolunteerAssignment getAssignment() {
        return assignment;
    }
}
