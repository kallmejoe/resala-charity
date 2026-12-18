package com.resala.facade;

import com.resala.admin.AdminService;
import com.resala.admin.AdminServiceProxy;
import com.resala.admin.AuditLog;
import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.RealAdminService;
import com.resala.admin.Skill;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SessionManager;
import com.resala.auth.User;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.Distribution;
import com.resala.beneficiary.DistributionPolicy;
import com.resala.beneficiary.ImpactNote;
import com.resala.command.AssignVolunteerCommand;
import com.resala.command.CommandManager;
import com.resala.command.RecordDistributionCommand;
import com.resala.command.RecordDonationCommand;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.donation.Donor;
import com.resala.event.AttendeeNotificationObserver;
import com.resala.event.AuditObserver;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.gui.ModelObserver;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Message;
import com.resala.notification.NotificationStrategy;
import com.resala.notification.Notifier;
import com.resala.notification.SmsStrategy;
import com.resala.notification.SocialStrategy;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import com.resala.payment.PaymentService;
import com.resala.report.DonationReport;
import com.resala.report.ImpactReport;
import com.resala.report.ReportGenerator;
import com.resala.report.VolunteerReport;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import com.resala.volunteer.VolunteerService;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * FACADE (like Head First's HomeTheaterFacade): the one class the controller talks to.
 * It wires the subsystems together and forwards each use case to the right service; the business rules
 * stay in the services. It is also the model's front door in MVC: after every change it notifies the
 * views (ModelObserver) so they can refresh.
 */
public class ResalaFacade {

    private final AuthService auth;
    private final DonationService donations;
    private final PaymentService payments;
    private final EventService events;
    private final VolunteerService volunteers;
    private final BeneficiaryService beneficiaries;
    private final AdminService admin;
    private final CommandManager commands;
    private ReportGenerator reports;
    private final Notifier notifier;
    private final EmailStrategy emailStrategy;
    private final List<ModelObserver> observers = new ArrayList<>();

    public ResalaFacade(Connection conn) {
        SessionManager session = new SessionManager();
        this.auth = new AuthService(conn, session);
        this.emailStrategy = new EmailStrategy();
        this.notifier = new Notifier(conn, emailStrategy);
        this.donations = new DonationService(conn, notifier);
        this.payments = new PaymentService(conn, new FakePaymentGatewayAdapter(new FakePaymentProvider()), donations);
        this.events = new EventService(conn);
        new AttendeeNotificationObserver(events, notifier, conn);
        new AuditObserver(events, conn);
        this.volunteers = new VolunteerService(conn, events);
        this.beneficiaries = new BeneficiaryService(conn);
        this.admin = new AdminServiceProxy(new RealAdminService(conn), session);
        this.commands = new CommandManager();
        this.reports = new DonationReport(donations);
    }

    // ================================================================ the diagram's use cases

    public User login(String username, String password) {
        User user = auth.login(username, password);
        notifyObservers();
        return user;
    }

    /** Records a donation as an undoable command. */
    public Donation donate(String type, DonationRequest data) {
        RecordDonationCommand cmd = new RecordDonationCommand(donations, type, data);
        commands.run(cmd);
        notifyObservers();
        return cmd.getDonation();
    }

    public Payment payDonation(long id, PaymentMethod method) {
        payments.setMethod(method);
        Payment payment = payments.pay(id, donations.getDonation(id).getAmount());
        notifyObservers();
        return payment;
    }

    public Event createEvent(EventRequest data) {
        Event event = events.createEvent(data);
        notifyObservers();
        return event;
    }

    /** Registers the logged-in user for an open event. */
    public EventRegistration registerForEvent(long eventId) {
        EventRegistration registration = events.register(eventId, requireUser().getId());
        notifyObservers();
        return registration;
    }

    public VolunteerAssignment assignVolunteer(long volId, long eventId) {
        return assignVolunteer(volId, eventId, "General help");
    }

    public List<Distribution> distribute(String item, int quantity) {
        List<Distribution> given = beneficiaries.distribute(item, quantity);
        notifyObservers();
        return given;
    }

    /** type: DONATIONS, VOLUNTEERS or IMPACT. The chosen report runs the same template method. */
    public String report(String type) {
        String name = type == null ? "" : type.toUpperCase();
        if (name.equals("VOLUNTEERS")) {
            reports = new VolunteerReport(volunteers);
        } else if (name.equals("IMPACT")) {
            reports = new ImpactReport(beneficiaries);
        } else {
            reports = new DonationReport(donations);
        }
        return reports.generate();
    }

    public String undo() {
        String undone = commands.undo();
        notifyObservers();
        return undone;
    }

    public List<Donation> myDonations() {
        return donations.donationsOf(myDonor().getId());
    }

    public List<EventRegistration> myRegistrations() {
        return events.registrationsOfUser(requireUser().getId());
    }

    public int myHours() {
        Volunteer me = myVolunteer().orElse(null);
        if (me == null) {
            return 0;
        }
        return me.getTotalHours();
    }

    public List<Message> getInbox() {
        return notifier.inbox(requireUser().getId());
    }

    public void sendMessage(long userId, String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Write a message first.");
        }
        notifier.send(userId, text.trim());
        notifyObservers();
    }

    // ================================================================ MVC: the model tells the views

    public void registerObserver(ModelObserver o) {
        if (!observers.contains(o)) {
            observers.add(o);
        }
    }

    public void notifyObservers() {
        for (ModelObserver o : List.copyOf(observers)) {
            o.modelChanged();
        }
    }

    // ================================================================ account

    public void logout() {
        auth.logout();
    }

    public User registerAccount(String username, String password) {
        return auth.register(username, password);
    }

    public User registerAccount(String username, String email, String password) {
        if (email == null || email.isBlank()) {
            return auth.register(username, password);
        }
        return auth.register(username, email, password, Role.USER);
    }

    public User currentUser() {
        return auth.getSession().getCurrentUser();
    }

    private User requireUser() {
        User user = currentUser();
        if (user == null) {
            throw new IllegalStateException("Please log in first.");
        }
        return user;
    }

    // ================================================================ donations and payments

    /** The donor profile of the logged-in user (created the first time). */
    public Donor myDonor() {
        User user = requireUser();
        return donations.donorForUser(user.getId(), user.getUsername(), user.getEmail());
    }

    public Payment payDonation(long id, PaymentMethod method, String details) {
        if (!method.validate(details)) {
            throw new IllegalArgumentException("The " + method.getName().toLowerCase() + " details are not valid.");
        }
        return payDonation(id, method);
    }

    public List<Donor> listDonors() { return donations.listDonors(); }

    public Donor addDonor(Donor donor) {
        Donor saved = donations.addDonor(donor);
        notifyObservers();
        return saved;
    }

    public void updateDonor(long id, Donor donor) {
        donations.updateDonor(id, donor);
        notifyObservers();
    }

    public void deleteDonor(long id) {
        donations.deleteDonor(id);
        notifyObservers();
    }

    public List<Donation> allDonations() { return donations.allDonations(); }

    public void cancelDonation(long id) {
        donations.cancel(id);
        notifyObservers();
    }

    public String receipt(long donationId, boolean tax, boolean thanks) {
        return donations.getReceipt(donationId, tax, thanks).getText();
    }

    public String yearlyStatement(long donorId, int year) { return donations.yearlyStatement(donorId, year); }

    public double totalRaised() { return donations.totalRaised(); }

    public List<Payment> paymentHistory() { return payments.history(); }

    public List<PaymentMethod> paymentMethods() { return payments.availableMethods(); }

    // ================================================================ events

    public List<Event> listEvents() { return events.listEvents(); }

    public List<Event> openEvents() { return events.listOpenEvents(); }

    public void updateEvent(long id, EventRequest data) {
        events.updateEvent(id, data);
        notifyObservers();
    }

    public void deleteEvent(long id) {
        events.deleteEvent(id);
        notifyObservers();
    }

    public void openEvent(long id) {
        events.openEvent(id);
        notifyObservers();
    }

    public void startEvent(long id) {
        events.startEvent(id);
        notifyObservers();
    }

    public void completeEvent(long id) {
        events.completeEvent(id);
        notifyObservers();
    }

    public void sendReminder(long id) {
        events.sendReminder(id);
        notifyObservers();
    }

    public List<EventRegistration> registrationsFor(long eventId) { return events.registrationsFor(eventId); }

    public void markAttended(long registrationId) {
        events.markAttended(registrationId);
        notifyObservers();
    }

    public List<EventType> eventTypes() { return events.listEventTypes(); }

    // ================================================================ volunteers

    public List<Volunteer> listVolunteers() { return volunteers.listVolunteers(); }

    public Volunteer addVolunteer(Volunteer volunteer) {
        Volunteer saved = volunteers.addVolunteer(volunteer);
        notifyObservers();
        return saved;
    }

    public void updateVolunteer(long id, Volunteer volunteer) {
        volunteers.updateVolunteer(id, volunteer);
        notifyObservers();
    }

    public void deleteVolunteer(long id) {
        volunteers.deleteVolunteer(id);
        notifyObservers();
    }

    /** Assigns a volunteer as an undoable command. */
    public VolunteerAssignment assignVolunteer(long volId, long eventId, String task) {
        AssignVolunteerCommand cmd = new AssignVolunteerCommand(volunteers, volId, eventId, task);
        commands.run(cmd);
        notifyObservers();
        return cmd.getAssignment();
    }

    public List<VolunteerAssignment> assignmentsOf(long volId) { return volunteers.assignmentsOf(volId); }

    public List<VolunteerAssignment> assignmentsFor(long eventId) { return volunteers.assignmentsFor(eventId); }

    public void logHours(long assignmentId, int hours) {
        volunteers.logHours(assignmentId, hours);
        notifyObservers();
    }

    public Certificate certificate(long volId) { return volunteers.getCertificate(volId); }

    public Optional<Volunteer> myVolunteer() { return volunteers.volunteerForUser(requireUser().getId()); }

    /** A logged-in user signs up as a volunteer. */
    public Volunteer becomeVolunteer(String name, String phone, List<Skill> skills, List<EventType> preferences) {
        if (myVolunteer().isPresent()) {
            throw new IllegalStateException("You are already a volunteer.");
        }
        Volunteer v = new Volunteer(0, requireUser().getId(), name, phone, true);
        v.setSkills(skills);
        v.setPreferredTypes(preferences);
        return addVolunteer(v);
    }

    /** Updates the logged-in user's own volunteer profile while preserving id and userId. */
    public Volunteer updateMyVolunteer(String name, String phone, List<Skill> skills, List<EventType> preferences, boolean available) {
        Volunteer existing = myVolunteer().orElse(null);
        if (existing == null) {
            throw new IllegalStateException("Please register as a volunteer first.");
        }
        Volunteer updated = new Volunteer(existing.getId(), existing.getUserId(), name, phone, available);
        updated.setSkills(skills == null ? List.of() : skills);
        updated.setPreferredTypes(preferences == null ? List.of() : preferences);
        volunteers.updateVolunteer(existing.getId(), updated);
        notifyObservers();
        return volunteers.getVolunteer(existing.getId());
    }

    /** Self-assigns the logged-in volunteer to an open event. */
    public VolunteerAssignment volunteerForEvent(long eventId, String task) {
        Volunteer me = myVolunteer().orElse(null);
        if (me == null) {
            throw new IllegalStateException("Please register as a volunteer first.");
        }
        Event event = events.getEvent(eventId);
        if (!"OPEN".equals(event.getStatus())) {
            throw new IllegalStateException("You can only volunteer for open events.");
        }
        VolunteerAssignment assignment = volunteers.assign(me.getId(), eventId, task);
        notifyObservers();
        return assignment;
    }

    public List<Skill> skills() { return volunteers.listSkills(); }

    // ================================================================ beneficiaries

    public List<Beneficiary> listBeneficiaries() { return beneficiaries.listBeneficiaries(); }

    public Beneficiary addBeneficiary(Beneficiary b) {
        Beneficiary saved = beneficiaries.addBeneficiary(b);
        notifyObservers();
        return saved;
    }

    public void updateBeneficiary(long id, Beneficiary b) {
        beneficiaries.updateBeneficiary(id, b);
        notifyObservers();
    }

    public void deleteBeneficiary(long id) {
        beneficiaries.deleteBeneficiary(id);
        notifyObservers();
    }

    /** Records aid for one beneficiary as an undoable command. */
    public Distribution giveAid(long beneficiaryId, String item, int quantity) {
        if (!beneficiaries.canReceive(beneficiaryId, item)) {
            throw new IllegalStateException("This beneficiary already received " + item + " in the last 30 days.");
        }
        RecordDistributionCommand cmd = new RecordDistributionCommand(beneficiaries, beneficiaryId, null, item, quantity);
        commands.run(cmd);
        notifyObservers();
        return cmd.getDistribution();
    }

    public void setPolicy(String name) {
        DistributionPolicy policy = null;
        for (DistributionPolicy p : beneficiaries.availablePolicies()) {
            if (p.getName().equalsIgnoreCase(name)) {
                policy = p;
                break;
            }
        }
        if (policy == null) {
            throw new IllegalArgumentException("Unknown policy: " + name);
        }
        beneficiaries.setPolicy(policy);
        notifyObservers();
    }

    public String policyName() { return beneficiaries.getPolicy().getName(); }

    public List<DistributionPolicy> policies() { return beneficiaries.availablePolicies(); }

    public List<Distribution> aidHistory(long beneficiaryId) { return beneficiaries.history(beneficiaryId); }

    public ImpactNote addImpactNote(String program, String note, int rating) {
        ImpactNote saved = beneficiaries.addImpactNote(program, note, rating);
        notifyObservers();
        return saved;
    }

    public String impactSummary() { return beneficiaries.impactSummary(); }

    public List<NeedType> needTypes() { return beneficiaries.listNeedTypes(); }

    // ================================================================ admin (through the protection proxy)

    public List<User> users() { return admin.listUsers(); }

    public void manageUser(User user) {
        admin.manageUser(user);
        notifyObservers();
    }

    public List<?> lookups(String table) { return admin.listLookups(table); }

    public void addLookup(String table, String name) {
        admin.addLookup(table, name);
        notifyObservers();
    }

    public void updateLookup(String table, long id, String name) {
        admin.updateLookup(table, id, name);
        notifyObservers();
    }

    public void deleteLookup(String table, long id) {
        admin.deleteLookup(table, id);
        notifyObservers();
    }

    public List<AuditLog> auditLog() { return admin.viewAuditLog(); }

    public boolean canUndo() { return commands.canUndo(); }

    public String nextUndo() { return commands.peek(); }

    // ================================================================ communication channel (Strategy at runtime)

    public void setChannel(String name) {
        String channel = name == null ? "" : name.toUpperCase();
        NotificationStrategy strategy;
        if (channel.equals("SMS")) {
            strategy = new SmsStrategy();
        } else if (channel.equals("SOCIAL")) {
            strategy = new SocialStrategy();
        } else {
            strategy = emailStrategy;      // default channel
        }
        notifier.setStrategy(strategy);
        notifyObservers();
    }

    public String channel() { return notifier.getStrategy().getName(); }

    public boolean isEmailConfigured() {
        return emailStrategy.isConfigured() || EmailStrategy.hasConfiguredApiKey();
    }

    public String lastEmailDeliveryStatus() {
        return emailStrategy.getLastDeliveryStatus();
    }
}
