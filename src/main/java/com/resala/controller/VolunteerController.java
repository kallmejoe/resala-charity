package com.resala.controller;

import com.resala.auth.SessionManager;
import com.resala.command.AssignVolunteerCommand;
import com.resala.command.CommandManager;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import com.resala.volunteer.VolunteerService;

import java.util.List;
import java.util.Map;

// mvc controller: volunteers, assignments, hours and certificates
public class VolunteerController implements Controller {

    public static final List<String> ACTIONS = List.of("listVolunteers", "addVolunteer", "updateVolunteer",
        "deleteVolunteer", "assignVolunteer", "assignmentsOf", "assignmentsFor", "logHours", "certificate", "myHours",
        "myVolunteer", "becomeVolunteer", "updateMyVolunteer", "volunteerForEvent", "skills", "undoVolunteers",
        "nextVolunteerUndo");
    public static final List<String> ADMIN_ONLY = List.of("listVolunteers", "addVolunteer", "updateVolunteer",
        "deleteVolunteer", "assignVolunteer", "assignmentsFor", "logHours", "undoVolunteers", "nextVolunteerUndo");

    private final VolunteerService volunteers;
    private final SessionManager session;
    private final ModelSubject model;
    // command pattern: this page has its own undo list
    private final CommandManager commands = new CommandManager();

    public VolunteerController(VolunteerService volunteers, SessionManager session, ModelSubject model) {
        this.volunteers = volunteers;
        this.session = session;
        this.model = model;
    }

    @Override
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "listVolunteers":
                return volunteers.listVolunteers();
            case "addVolunteer":
                Volunteer added = volunteers.addVolunteer(volunteer(in, 0));
                model.notifyObservers();
                return added;
            case "updateVolunteer":
                volunteers.updateVolunteer(Input.lng(in, "id"), volunteer(in, Input.lng(in, "id")));
                model.notifyObservers();
                return null;
            case "deleteVolunteer":
                volunteers.deleteVolunteer(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "assignVolunteer":
                AssignVolunteerCommand cmd = new AssignVolunteerCommand(volunteers, Input.lng(in, "volunteerId"),
                    Input.lng(in, "eventId"), Input.str(in, "task"));
                commands.run(cmd);
                model.notifyObservers();
                return cmd.getAssignment();
            case "assignmentsOf":
                long volId = Input.lng(in, "volunteerId");
                requireOwnVolunteer(volId);
                return volunteers.assignmentsOf(volId);
            case "assignmentsFor":
                return volunteers.assignmentsFor(Input.lng(in, "eventId"));
            case "logHours":
                volunteers.logHours(Input.lng(in, "assignmentId"), Input.integer(in, "hours"));
                model.notifyObservers();
                return null;
            case "certificate":
                long certificateFor = Input.lng(in, "volunteerId");
                requireOwnVolunteer(certificateFor);
                return volunteers.getCertificate(certificateFor);
            case "myHours":
                Volunteer me = myVolunteer();
                return me == null ? 0 : me.getTotalHours();
            case "myVolunteer":
                return myVolunteer();
            case "becomeVolunteer":
                Volunteer joined = volunteers.becomeVolunteer(session.getCurrentUser().getId(), Input.str(in, "name"),
                    Input.str(in, "phone"), Input.skills(in), Input.eventTypes(in));
                model.notifyObservers();
                return joined;
            case "updateMyVolunteer":
                Volunteer updated = updateMyVolunteer(in);
                model.notifyObservers();
                return updated;
            case "volunteerForEvent":
                VolunteerAssignment assignment = volunteers.volunteerForEvent(requireMyVolunteer().getId(),
                    Input.lng(in, "eventId"), Input.str(in, "task"));
                model.notifyObservers();
                return assignment;
            case "skills":
                return volunteers.listSkills();
            case "undoVolunteers":
                String undone = commands.undo();
                model.notifyObservers();
                return undone;
            case "nextVolunteerUndo":
                return commands.peek();
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    // called on login and logout, so no one undoes someone else's work
    public void clearUndo() {
        commands.clear();
    }

    private Volunteer myVolunteer() {
        return volunteers.volunteerForUser(session.getCurrentUser().getId()).orElse(null);
    }

    private Volunteer requireMyVolunteer() {
        Volunteer me = myVolunteer();
        if (me == null) {
            throw new IllegalStateException("Please register as a volunteer first.");
        }
        return me;
    }

    // a user can only see their own volunteer profile, an admin can see any
    private void requireOwnVolunteer(long volId) {
        if (session.isAdmin()) {
            return;
        }
        Volunteer me = myVolunteer();
        if (me == null || me.getId() != volId) {
            throw new IllegalStateException("You can only see your own volunteer profile.");
        }
    }

    private Volunteer updateMyVolunteer(Map<String, Object> in) {
        Volunteer existing = requireMyVolunteer();
        Volunteer changed = new Volunteer(existing.getId(), existing.getUserId(), Input.str(in, "name"),
            Input.str(in, "phone"), Input.boolOrTrue(in, "available"));
        changed.setSkills(Input.skills(in));
        changed.setPreferredTypes(Input.eventTypes(in));
        volunteers.updateVolunteer(existing.getId(), changed);
        return volunteers.getVolunteer(existing.getId());
    }

    private static Volunteer volunteer(Map<String, Object> in, long id) {
        Volunteer v = new Volunteer(id, 0, Input.str(in, "name"), Input.str(in, "phone"), Input.boolOrTrue(in, "available"));
        v.setSkills(Input.skills(in));
        v.setPreferredTypes(Input.eventTypes(in));
        return v;
    }
}
