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
        Map<String, Object> in = input == null ? Map.of() : input;
        return switch (action) {
            // ---- account
            case "login" -> facade.login(str(in, "username"), str(in, "password"));
            case "logout" -> { facade.logout(); yield null; }
            case "register" -> facade.registerAccount(str(in, "username"), str(in, "email"), str(in, "password"));
            case "currentUser" -> facade.currentUser();
            // ---- donations and payments
            case "myDonations" -> facade.myDonations();
            case "myDonor" -> facade.myDonor();
            case "donate" -> facade.donate(str(in, "type"), donationRequest(in));
            case "pay" -> facade.payDonation(lng(in, "donationId"), PaymentService.methodNamed(str(in, "method")), str(in, "details"));
            case "paymentMethods" -> facade.paymentMethods();
            case "paymentHistory" -> facade.paymentHistory();
            case "receipt" -> facade.receipt(lng(in, "donationId"), bool(in, "tax"), bool(in, "thanks"));
            case "yearlyStatement" -> facade.yearlyStatement(lng(in, "donorId"), (int) lng(in, "year"));
            case "listDonors" -> facade.listDonors();
            case "addDonor" -> facade.addDonor(new Donor(0, 0, str(in, "name"), str(in, "email"), str(in, "phone")));
            case "updateDonor" -> { facade.updateDonor(lng(in, "id"), new Donor(lng(in, "id"), 0, str(in, "name"), str(in, "email"), str(in, "phone"))); yield null; }
            case "deleteDonor" -> { facade.deleteDonor(lng(in, "id")); yield null; }
            case "allDonations" -> facade.allDonations();
            case "cancelDonation" -> { facade.cancelDonation(lng(in, "donationId")); yield null; }
            case "totalRaised" -> facade.totalRaised();
            // ---- events
            case "listEvents" -> facade.listEvents();
            case "openEvents" -> facade.openEvents();
            case "createEvent" -> facade.createEvent(eventRequest(in));
            case "updateEvent" -> { facade.updateEvent(lng(in, "id"), eventRequest(in)); yield null; }
            case "deleteEvent" -> { facade.deleteEvent(lng(in, "id")); yield null; }
            case "openEvent" -> { facade.openEvent(lng(in, "id")); yield null; }
            case "startEvent" -> { facade.startEvent(lng(in, "id")); yield null; }
            case "completeEvent" -> { facade.completeEvent(lng(in, "id")); yield null; }
            case "sendReminder" -> { facade.sendReminder(lng(in, "id")); yield null; }
            case "registerForEvent" -> facade.registerForEvent(lng(in, "eventId"));
            case "myRegistrations" -> facade.myRegistrations();
            case "registrationsFor" -> facade.registrationsFor(lng(in, "eventId"));
            case "markAttended" -> { facade.markAttended(lng(in, "registrationId")); yield null; }
            case "eventTypes" -> facade.eventTypes();
            // ---- volunteers
            case "listVolunteers" -> facade.listVolunteers();
            case "addVolunteer" -> facade.addVolunteer(volunteer(in, 0));
            case "updateVolunteer" -> { facade.updateVolunteer(lng(in, "id"), volunteer(in, lng(in, "id"))); yield null; }
            case "deleteVolunteer" -> { facade.deleteVolunteer(lng(in, "id")); yield null; }
            case "assignVolunteer" -> facade.assignVolunteer(lng(in, "volunteerId"), lng(in, "eventId"), str(in, "task"));
            case "assignmentsOf" -> facade.assignmentsOf(lng(in, "volunteerId"));
            case "assignmentsFor" -> facade.assignmentsFor(lng(in, "eventId"));
            case "logHours" -> { facade.logHours(lng(in, "assignmentId"), (int) lng(in, "hours")); yield null; }
            case "certificate" -> facade.certificate(lng(in, "volunteerId"));
            case "myHours" -> facade.myHours();
            case "myVolunteer" -> facade.myVolunteer().orElse(null);
            case "becomeVolunteer" -> facade.becomeVolunteer(str(in, "name"), str(in, "phone"), list(in, "skills", Skill.class),
                list(in, "preferences", EventType.class));
            case "updateMyVolunteer" -> facade.updateMyVolunteer(str(in, "name"), str(in, "phone"), list(in, "skills", Skill.class),
                list(in, "preferences", EventType.class), !in.containsKey("available") || bool(in, "available"));
            case "volunteerForEvent" -> facade.volunteerForEvent(lng(in, "eventId"), str(in, "task"));
            case "skills" -> facade.skills();
            // ---- beneficiaries
            case "listBeneficiaries" -> facade.listBeneficiaries();
            case "addBeneficiary" -> facade.addBeneficiary(beneficiary(in, 0));
            case "updateBeneficiary" -> { facade.updateBeneficiary(lng(in, "id"), beneficiary(in, lng(in, "id"))); yield null; }
            case "deleteBeneficiary" -> { facade.deleteBeneficiary(lng(in, "id")); yield null; }
            case "giveAid" -> facade.giveAid(lng(in, "beneficiaryId"), str(in, "item"), (int) lng(in, "quantity"));
            case "distribute" -> facade.distribute(str(in, "item"), (int) lng(in, "quantity"));
            case "setPolicy" -> { facade.setPolicy(str(in, "policy")); yield null; }
            case "policyName" -> facade.policyName();
            case "policies" -> facade.policies();
            case "aidHistory" -> facade.aidHistory(lng(in, "beneficiaryId"));
            case "addImpactNote" -> facade.addImpactNote(str(in, "program"), str(in, "note"), (int) lng(in, "rating"));
            case "impactSummary" -> facade.impactSummary();
            case "needTypes" -> facade.needTypes();
            // ---- admin
            case "users" -> facade.users();
            case "manageUser" -> { facade.manageUser(managedUser(in)); yield null; }
            case "lookups" -> facade.lookups(str(in, "table"));
            case "addLookup" -> { facade.addLookup(str(in, "table"), str(in, "name")); yield null; }
            case "updateLookup" -> { facade.updateLookup(str(in, "table"), lng(in, "id"), str(in, "name")); yield null; }
            case "deleteLookup" -> { facade.deleteLookup(str(in, "table"), lng(in, "id")); yield null; }
            case "auditLog" -> facade.auditLog();
            case "report" -> facade.report(str(in, "type"));
            case "undo" -> facade.undo();
            case "canUndo" -> facade.canUndo();
            case "nextUndo" -> facade.nextUndo();
            // ---- communication
            case "inbox" -> facade.getInbox();
            case "sendMessage" -> { facade.sendMessage(lng(in, "userId"), str(in, "text")); yield null; }
            case "setChannel" -> { facade.setChannel(str(in, "channel")); yield null; }
            case "channel" -> facade.channel();
            case "emailConfigured" -> facade.isEmailConfigured();
            case "lastEmailStatus" -> facade.lastEmailDeliveryStatus();
            default -> throw new IllegalArgumentException("Unknown action: " + action);
        };
    }

    // ---------------------------------------------------------------- reading the typed values

    private static DonationRequest donationRequest(Map<String, Object> in) {
        return new DonationRequest(lng(in, "donorId"), dbl(in, "amount"), LocalDate.now(), lng(in, "campaignEventId"),
            null, str(in, "checkNumber"), str(in, "bankName"), str(in, "item"), (int) lng(in, "quantity"));
    }

    private static EventRequest eventRequest(Map<String, Object> in) {
        Object type = in.get("type");
        long typeId = type instanceof EventType t ? t.id() : lng(in, "typeId");
        return new EventRequest(str(in, "title"), date(in, "date"), str(in, "location"), (int) lng(in, "capacity"), typeId);
    }

    private static Volunteer volunteer(Map<String, Object> in, long id) {
        Volunteer v = new Volunteer(id, 0, str(in, "name"), str(in, "phone"), !in.containsKey("available") || bool(in, "available"));
        v.setSkills(list(in, "skills", Skill.class));
        v.setPreferredTypes(list(in, "preferences", EventType.class));
        return v;
    }

    private static Beneficiary beneficiary(Map<String, Object> in, long id) {
        Object need = in.get("needType");
        return new Beneficiary(id, str(in, "name"), (int) lng(in, "familySize"), need instanceof NeedType n ? n : null,
            (int) lng(in, "needLevel"), LocalDate.now());
    }

    private static User managedUser(Map<String, Object> in) {
        User u = (User) in.get("user");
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
        if (v instanceof Number n) {
            return n.longValue();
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
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a number.");
        }
    }

    private static boolean bool(Map<String, Object> in, String key) {
        Object v = in.get(key);
        return v instanceof Boolean b ? b : v != null && Boolean.parseBoolean(v.toString());
    }

    private static LocalDate date(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v instanceof LocalDate d) {
            return d;
        }
        return v == null || v.toString().isBlank() ? null : LocalDate.parse(v.toString().trim());
    }

    private static <T> List<T> list(Map<String, Object> in, String key, Class<T> type) {
        Object v = in.get(key);
        if (v == null) {
            return List.of();
        }
        if (type.isInstance(v)) {
            return List.of(type.cast(v));
        }
        if (v instanceof List<?> l) {
            return l.stream().filter(type::isInstance).map(type::cast).toList();
        }
        return List.of();
    }
}
