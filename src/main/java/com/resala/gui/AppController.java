package com.resala.gui;

import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.beneficiary.Beneficiary;
import com.resala.donation.DonationRequest;
import com.resala.donation.Donor;
import com.resala.event.EventRequest;
import com.resala.facade.ResalaFacade;
import com.resala.payment.PaymentService;
import com.resala.volunteer.Volunteer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MVC controller: turns each user action from the view into a call on the ResalaFacade.
 * It holds no business rules; it only reads the typed values and picks the facade method.
 */
public class AppController implements Controller {

    private final ResalaFacade facade;

    public AppController(ResalaFacade facade) {
        this.facade = facade;
    }

    @Override
    public Object handle(String action, Map<String, Object> input) {
        Map<String, Object> in = input;
        if (in == null) {
            in = new HashMap<>();
        }
        switch (action) {
            // ---- account
            case "login": return facade.login(str(in, "username"), str(in, "password"));
            case "logout": facade.logout(); return null;
            case "register": return facade.registerAccount(str(in, "username"), str(in, "email"), str(in, "password"));
            case "currentUser": return facade.currentUser();
            case "changePassword": facade.changePassword(str(in, "oldPassword"), str(in, "newPassword")); return null;
            // ---- donations and payments
            case "myDonations": return facade.myDonations();
            case "myDonor": return facade.myDonor();
            case "donate": return facade.donate(str(in, "type"), donationRequest(in));
            case "pay": return facade.payDonation(lng(in, "donationId"), PaymentService.methodNamed(str(in, "method")), str(in, "details"));
            case "paymentMethods": return facade.paymentMethods();
            case "paymentHistory": return facade.paymentHistory();
            case "receipt": return facade.receipt(lng(in, "donationId"), bool(in, "tax"), bool(in, "thanks"));
            case "yearlyStatement": return facade.yearlyStatement(lng(in, "donorId"), (int) lng(in, "year"));
            case "listDonors": return facade.listDonors();
            case "addDonor": return facade.addDonor(new Donor(0, 0, str(in, "name"), str(in, "email"), str(in, "phone")));
            case "updateDonor": facade.updateDonor(lng(in, "id"), new Donor(lng(in, "id"), 0, str(in, "name"), str(in, "email"), str(in, "phone"))); return null;
            case "deleteDonor": facade.deleteDonor(lng(in, "id")); return null;
            case "allDonations": return facade.allDonations();
            case "cancelDonation": facade.cancelDonation(lng(in, "donationId")); return null;
            case "totalRaised": return facade.totalRaised();
            // ---- events
            case "listEvents": return facade.listEvents();
            case "openEvents": return facade.openEvents();
            case "createEvent": return facade.createEvent(eventRequest(in));
            case "updateEvent": facade.updateEvent(lng(in, "id"), eventRequest(in)); return null;
            case "deleteEvent": facade.deleteEvent(lng(in, "id")); return null;
            case "openEvent": facade.openEvent(lng(in, "id")); return null;
            case "startEvent": facade.startEvent(lng(in, "id")); return null;
            case "completeEvent": facade.completeEvent(lng(in, "id")); return null;
            case "sendReminder": facade.sendReminder(lng(in, "id")); return null;
            case "registerForEvent": return facade.registerForEvent(lng(in, "eventId"));
            case "myRegistrations": return facade.myRegistrations();
            case "registrationsFor": return facade.registrationsFor(lng(in, "eventId"));
            case "markAttended": facade.markAttended(lng(in, "registrationId")); return null;
            case "eventTypes": return facade.eventTypes();
            // ---- volunteers
            case "listVolunteers": return facade.listVolunteers();
            case "addVolunteer": return facade.addVolunteer(volunteer(in, 0));
            case "updateVolunteer": facade.updateVolunteer(lng(in, "id"), volunteer(in, lng(in, "id"))); return null;
            case "deleteVolunteer": facade.deleteVolunteer(lng(in, "id")); return null;
            case "assignVolunteer": return facade.assignVolunteer(lng(in, "volunteerId"), lng(in, "eventId"), str(in, "task"));
            case "assignmentsOf": return facade.assignmentsOf(lng(in, "volunteerId"));
            case "assignmentsFor": return facade.assignmentsFor(lng(in, "eventId"));
            case "logHours": facade.logHours(lng(in, "assignmentId"), (int) lng(in, "hours")); return null;
            case "certificate": return facade.certificate(lng(in, "volunteerId"));
            case "myHours": return facade.myHours();
            case "myVolunteer": return facade.myVolunteer().orElse(null);
            case "becomeVolunteer": return facade.becomeVolunteer(str(in, "name"), str(in, "phone"), skills(in), eventTypes(in));
            case "updateMyVolunteer": return facade.updateMyVolunteer(str(in, "name"), str(in, "phone"), skills(in), eventTypes(in),
                !in.containsKey("available") || bool(in, "available"));
            case "volunteerForEvent": return facade.volunteerForEvent(lng(in, "eventId"), str(in, "task"));
            case "skills": return facade.skills();
            // ---- beneficiaries
            case "listBeneficiaries": return facade.listBeneficiaries();
            case "addBeneficiary": return facade.addBeneficiary(beneficiary(in, 0));
            case "updateBeneficiary": facade.updateBeneficiary(lng(in, "id"), beneficiary(in, lng(in, "id"))); return null;
            case "deleteBeneficiary": facade.deleteBeneficiary(lng(in, "id")); return null;
            case "giveAid": return facade.giveAid(lng(in, "beneficiaryId"), str(in, "item"), (int) lng(in, "quantity"));
            case "distribute": return facade.distribute(str(in, "item"), (int) lng(in, "quantity"));
            case "previewDistribution": return facade.previewDistribution(str(in, "item"), (int) lng(in, "quantity"), str(in, "policy"));
            case "setPolicy": facade.setPolicy(str(in, "policy")); return null;
            case "policyName": return facade.policyName();
            case "policies": return facade.policies();
            case "aidHistory": return facade.aidHistory(lng(in, "beneficiaryId"));
            case "addImpactNote": return facade.addImpactNote(str(in, "program"), str(in, "note"), (int) lng(in, "rating"));
            case "impactSummary": return facade.impactSummary();
            case "needTypes": return facade.needTypes();
            // ---- admin
            case "users": return facade.users();
            case "manageUser": facade.manageUser(managedUser(in)); return null;
            case "lookups": return facade.lookups(str(in, "table"));
            case "addLookup": facade.addLookup(str(in, "table"), str(in, "name")); return null;
            case "updateLookup": facade.updateLookup(str(in, "table"), lng(in, "id"), str(in, "name")); return null;
            case "deleteLookup": facade.deleteLookup(str(in, "table"), lng(in, "id")); return null;
            case "auditLog": return facade.auditLog();
            case "report": return facade.report(str(in, "type"));
            case "undo": return facade.undo();
            case "canUndo": return facade.canUndo();
            case "nextUndo": return facade.nextUndo();
            case "undoHistory": return facade.undoHistory();
            // ---- communication
            case "inbox": return facade.getInbox();
            case "sendMessage": facade.sendMessage(lng(in, "userId"), str(in, "text")); return null;
            case "setChannel": facade.setChannel(str(in, "channel")); return null;
            case "channel": return facade.channel();
            case "emailConfigured": return facade.isEmailConfigured();
            case "lastEmailStatus": return facade.lastEmailDeliveryStatus();
            default: throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    // ---------------------------------------------------------------- reading the typed values

    private static DonationRequest donationRequest(Map<String, Object> in) {
        return new DonationRequest(lng(in, "donorId"), dbl(in, "amount"), LocalDate.now(), lng(in, "campaignEventId"),
            null, str(in, "checkNumber"), str(in, "bankName"), str(in, "item"), (int) lng(in, "quantity"));
    }

    private static EventRequest eventRequest(Map<String, Object> in) {
        Object type = in.get("type");
        long typeId;
        if (type instanceof EventType) {
            typeId = ((EventType) type).id();
        } else {
            typeId = lng(in, "typeId");
        }
        return new EventRequest(str(in, "title"), date(in, "date"), str(in, "location"), (int) lng(in, "capacity"), typeId);
    }

    private static Volunteer volunteer(Map<String, Object> in, long id) {
        Volunteer v = new Volunteer(id, 0, str(in, "name"), str(in, "phone"), !in.containsKey("available") || bool(in, "available"));
        v.setSkills(skills(in));
        v.setPreferredTypes(eventTypes(in));
        return v;
    }

    private static Beneficiary beneficiary(Map<String, Object> in, long id) {
        Object need = in.get("needType");
        NeedType needType = null;
        if (need instanceof NeedType) {
            needType = (NeedType) need;
        }
        return new Beneficiary(id, str(in, "name"), (int) lng(in, "familySize"), needType,
            (int) lng(in, "needLevel"), LocalDate.now());
    }

    /** A copy of the user with the new role or active flag, so the table row only changes once the save works. */
    private static User managedUser(Map<String, Object> in) {
        User row = (User) in.get("user");
        User u = new User(row.getId(), row.getUsername(), row.getEmail(), row.getPasswordHash(),
            row.getRole(), row.isActive(), row.getCreatedAt());
        if (in.containsKey("role")) {
            u.setRole(Role.valueOf(str(in, "role")));
        }
        if (in.containsKey("active")) {
            u.setActive(bool(in, "active"));
        }
        return u;
    }

    private static String str(Map<String, Object> in, String key) {
        Object v = in.get(key);
        return v == null ? null : v.toString().trim();
    }

    private static long lng(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v == null || v.toString().isBlank()) {
            return 0;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return Long.parseLong(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a whole number.");
        }
    }

    private static double dbl(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v == null || v.toString().isBlank()) {
            return 0;
        }
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        try {
            return Double.parseDouble(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a number.");
        }
    }

    private static boolean bool(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        return v != null && Boolean.parseBoolean(v.toString());
    }

    private static LocalDate date(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v instanceof LocalDate) {
            return (LocalDate) v;
        }
        if (v == null || v.toString().isBlank()) {
            return null;
        }
        return LocalDate.parse(v.toString().trim());
    }

    /** The form sends one Skill or a list of them. */
    private static List<Skill> skills(Map<String, Object> in) {
        List<Skill> out = new ArrayList<>();
        Object v = in.get("skills");
        if (v instanceof Skill) {
            out.add((Skill) v);
        } else if (v instanceof List) {
            for (Object item : (List<?>) v) {
                if (item instanceof Skill) {
                    out.add((Skill) item);
                }
            }
        }
        return out;
    }

    /** The form sends one EventType or a list of them (the volunteer's preferred event types). */
    private static List<EventType> eventTypes(Map<String, Object> in) {
        List<EventType> out = new ArrayList<>();
        Object v = in.get("preferences");
        if (v instanceof EventType) {
            out.add((EventType) v);
        } else if (v instanceof List) {
            for (Object item : (List<?>) v) {
                if (item instanceof EventType) {
                    out.add((EventType) item);
                }
            }
        }
        return out;
    }
}
