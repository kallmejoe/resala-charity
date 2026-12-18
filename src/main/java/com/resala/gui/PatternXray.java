package com.resala.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Demo helper (not a pattern): for a user action, the design patterns that ran, in order.
 * It is a fixed table written by hand from the code, so the pattern classes themselves are not touched.
 * Each step is {pattern, what happened}.
 */
public final class PatternXray {

    private PatternXray() {}

    /** The steps for one action, or null when the action is not worth showing (e.g. loading a list). */
    public static List<String[]> stepsFor(String action, Map<String, Object> input) {
        List<String[]> middle = new ArrayList<>();
        boolean changesData = true;
        switch (action) {
            case "donate":
                middle.add(step("Command", "RecordDonationCommand.execute() ran, and CommandManager kept it so it can be undone"));
                middle.add(step("Factory Method", creatorFor(text(input, "type")) + ".createDonation() built the donation"));
                if (!"ONLINE".equalsIgnoreCase(text(input, "type"))) {
                    middle.add(step("Strategy", "Notifier thanked the donor through its current channel strategy"));
                }
                break;
            case "pay":
                middle.add(step("Strategy", "PaymentService used the chosen PaymentMethod (" + text(input, "method") + ") for its fee() and validate()"));
                middle.add(step("Adapter", "FakePaymentGatewayAdapter.charge() turned the call into FakePaymentProvider.makePayment() in piastres"));
                middle.add(step("Strategy", "Notifier thanked the donor through its current channel strategy"));
                break;
            case "receipt":
                changesData = false;
                middle.add(step("Decorator", receiptLayers(input)));
                break;
            case "createEvent":
            case "updateEvent":
            case "deleteEvent":
            case "sendReminder":
                middle.add(observerStep());
                break;
            case "openEvent":
            case "startEvent":
            case "completeEvent":
                middle.add(step("State", "Event." + verbOf(action) + "() was handled by the event's current state object, which moved it to the next state"));
                middle.add(observerStep());
                break;
            case "registerForEvent":
                middle.add(step("State", "Event.register(): only OpenState lets people register"));
                break;
            case "assignVolunteer":
                middle.add(step("Command", "AssignVolunteerCommand.execute() ran, and CommandManager kept it so it can be undone"));
                break;
            case "giveAid":
                middle.add(step("Command", "RecordDistributionCommand.execute() ran, and CommandManager kept it so it can be undone"));
                break;
            case "distribute":
                middle.add(step("Strategy", "BeneficiaryService split the items with its current DistributionPolicy"));
                break;
            case "setPolicy":
                middle.add(step("Strategy", "BeneficiaryService.setPolicy() swapped the split rule while the app runs"));
                break;
            case "report":
                changesData = false;
                middle.add(step("Template Method", reportSteps(text(input, "type"))));
                break;
            case "undo":
                middle.add(step("Command", "CommandManager.undo() took the last command off its stack and called its undo()"));
                break;
            case "sendMessage":
                middle.add(step("Strategy", "Notifier.send() used its current NotificationStrategy"));
                break;
            case "setChannel":
                middle.add(step("Strategy", "Notifier.setStrategy() now uses the " + text(input, "channel") + " strategy"));
                break;
            case "manageUser":
            case "addLookup":
            case "updateLookup":
            case "deleteLookup":
                middle.add(step("Proxy", "AdminServiceProxy checked that you are an admin, then passed the call to RealAdminService"));
                break;
            case "certificate":
                changesData = false;
                break;
            case "login":
            case "addDonor":
            case "updateDonor":
            case "deleteDonor":
            case "cancelDonation":
            case "markAttended":
            case "addVolunteer":
            case "updateVolunteer":
            case "deleteVolunteer":
            case "logHours":
            case "becomeVolunteer":
            case "updateMyVolunteer":
            case "volunteerForEvent":
            case "addBeneficiary":
            case "updateBeneficiary":
            case "deleteBeneficiary":
            case "addImpactNote":
                break;
            default:
                return null; // a query that only loads data for a screen
        }

        List<String[]> steps = new ArrayList<>();
        steps.add(step("MVC", "The view sent \"" + action + "\" to its Controller (AppController.handle)"));
        steps.add(step("Facade", "AppController called ResalaFacade." + facadeMethod(action) + "()"));
        steps.addAll(middle);
        if (changesData) {
            steps.add(step("Observer", "ResalaFacade.notifyObservers(): the window (a ModelObserver) redrew itself"));
        }
        return steps;
    }

    /** A readable name for the action, e.g. "registerForEvent" -> "Register for event". */
    public static String titleOf(String action) {
        StringBuilder title = new StringBuilder();
        for (int i = 0; i < action.length(); i++) {
            char c = action.charAt(i);
            if (i == 0) {
                title.append(Character.toUpperCase(c));
            } else if (Character.isUpperCase(c)) {
                title.append(' ').append(Character.toLowerCase(c));
            } else {
                title.append(c);
            }
        }
        return title.toString();
    }

    private static String[] step(String pattern, String text) {
        return new String[] {pattern, text};
    }

    private static String[] observerStep() {
        return step("Observer", "EventService.notifyObservers(): AttendeeNotificationObserver messaged the attendees and AuditObserver wrote the audit log");
    }

    private static String facadeMethod(String action) {
        if (action.equals("pay")) {
            return "payDonation";
        }
        return action;
    }

    private static String creatorFor(String type) {
        if ("CHECK".equalsIgnoreCase(type)) {
            return "CheckDonationCreator";
        }
        if ("IN_KIND".equalsIgnoreCase(type)) {
            return "InKindDonationCreator";
        }
        return "OnlineDonationCreator";
    }

    private static String verbOf(String action) {
        if (action.equals("openEvent")) {
            return "open";
        }
        if (action.equals("startEvent")) {
            return "start";
        }
        return "complete";
    }

    private static String receiptLayers(Map<String, Object> input) {
        String text = "BasicReceipt";
        if (Boolean.TRUE.equals(input.get("tax"))) {
            text = "TaxReceiptDecorator wrapping " + text;
        }
        if (Boolean.TRUE.equals(input.get("thanks"))) {
            text = "ThankYouReceiptDecorator wrapping " + text;
        }
        return text + "; getText() ran through every layer";
    }

    private static String reportSteps(String type) {
        if ("VOLUNTEERS".equalsIgnoreCase(type)) {
            return "ReportGenerator.generate() ran its fixed steps; VolunteerReport filled title() and body(), and its includeTotals() hook said no totals";
        }
        if ("IMPACT".equalsIgnoreCase(type)) {
            return "ReportGenerator.generate() ran its fixed steps; ImpactReport filled title() and body()";
        }
        return "ReportGenerator.generate() ran its fixed steps; DonationReport filled title() and body()";
    }

    private static String text(Map<String, Object> input, String key) {
        Object value = input == null ? null : input.get(key);
        return value == null ? "" : value.toString();
    }
}
