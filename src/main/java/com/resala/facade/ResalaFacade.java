package com.resala.facade;

import com.resala.admin.AdminService;
import com.resala.admin.AdminServiceProxy;
import com.resala.admin.AuditLog;
import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.RealAdminService;
import com.resala.admin.Skill;
import com.resala.auth.AuthError;
import com.resala.auth.AuthException;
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
import java.util.Map;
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
        new AuditObserver(events, conn, session);
        this.volunteers = new VolunteerService(conn, events);
        this.beneficiaries = new BeneficiaryService(conn);
        this.admin = new AdminServiceProxy(new RealAdminService(conn, session), session);
        this.commands = new CommandManager();
        this.reports = new DonationReport(donations);
    }

    // ================================================================ the diagram's use cases

    public User login(String username, String password) {
        User user = auth.login(username, password);
        commands.clear(); // the undo list belongs to the person who is logged in
        notifyObservers();
        return user;
    }

    /** Records a donation as an undoable command. */
    public Donation donate(String type, DonationRequest data) {
        requireOwnDonor(data.donorId());
        RecordDonationCommand cmd = new RecordDonationCommand(donations, type, data);
        commands.run(cmd);
        notifyObservers();
        return cmd.getDonation();
    }

    public Payment payDonation(long id, PaymentMethod method) {
        Donation donation = donations.getDonation(id);
        requireOwnDonor(donation.getDonorId());
        payments.setMethod(method);
        Payment payment = payments.pay(id, donation.getAmount());
        notifyObservers();
        return payment;
    }

    public Event createEvent(EventRequest data) {
        requireAdmin();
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
        requireAdmin();
        List<Distribution> given = beneficiaries.distribute(item, quantity);
        notifyObservers();
        return given;
    }

    /** type: DONATIONS, VOLUNTEERS or IMPACT. The chosen report runs the same template method. */
    public String report(String type) {
        requireAdmin();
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
        requireAdmin();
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
        requireAdmin();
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
        commands.clear();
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

    /** The logged-in user changes their own password (the old one must be right). */
    public void changePassword(String oldPassword, String newPassword) {
        auth.changePassword(requireUser().getId(), oldPassword, newPassword);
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

    private boolean isAdmin() {
        User user = currentUser();
        return user != null && user.getRole() == Role.ADMIN;
    }

    /** Staff-only actions: a normal USER only uses the "my ..." screens. */
    private void requireAdmin() {
        requireUser();
        if (!isAdmin()) {
            throw new AuthException(AuthError.ACCESS_DENIED, "Only an admin can do this.");
        }
    }

    /** A normal USER may only use their own donor profile (an admin may use any). */
    private void requireOwnDonor(long donorId) {
        if (!isAdmin() && myDonor().getId() != donorId) {
            throw new AuthException(AuthError.ACCESS_DENIED, "You can only use your own donor profile.");
        }
    }

    /** A normal USER may only use their own volunteer profile (an admin may use any). */
    private void requireOwnVolunteer(long volId) {
        if (isAdmin()) {
            return;
        }
        Volunteer me = myVolunteer().orElse(null);
        if (me == null || me.getId() != volId) {
            throw new AuthException(AuthError.ACCESS_DENIED, "You can only see your own volunteer profile.");
        }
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

    public List<Donor> listDonors() {
        requireAdmin();
        return donations.listDonors();
    }

    public Donor addDonor(Donor donor) {
        requireAdmin();
        Donor saved = donations.addDonor(donor);
        notifyObservers();
        return saved;
    }

    public void updateDonor(long id, Donor donor) {
        requireAdmin();
        donations.updateDonor(id, donor);
        notifyObservers();
    }

    public void deleteDonor(long id) {
        requireAdmin();
        donations.deleteDonor(id);
        notifyObservers();
    }

    public List<Donation> allDonations() {
        requireAdmin();
        return donations.allDonations();
    }

    public void cancelDonation(long id) {
        requireAdmin();
        donations.cancel(id);
        notifyObservers();
    }

    public String receipt(long donationId, boolean tax, boolean thanks) {
        requireOwnDonor(donations.getDonation(donationId).getDonorId());
        return donations.getReceipt(donationId, tax, thanks).getText();
    }

    public String yearlyStatement(long donorId, int year) {
        requireOwnDonor(donorId);
        return donations.yearlyStatement(donorId, year);
    }

    public double totalRaised() {
        requireAdmin();
        return donations.totalRaised();
    }

    public List<Payment> paymentHistory() {
        requireAdmin();
        return payments.history();
    }

    public List<PaymentMethod> paymentMethods() { return payments.availableMethods(); }

    // ================================================================ events

    public List<Event> listEvents() { return events.listEvents(); }

    public List<Event> openEvents() { return events.listOpenEvents(); }

    public void updateEvent(long id, EventRequest data) {
        requireAdmin();
        events.updateEvent(id, data);
        notifyObservers();
    }

    public void deleteEvent(long id) {
        requireAdmin();
        events.deleteEvent(id);
        notifyObservers();
    }

    public void openEvent(long id) {
        requireAdmin();
        events.openEvent(id);
        notifyObservers();
    }

    public void startEvent(long id) {
        requireAdmin();
        events.startEvent(id);
        notifyObservers();
    }

    public void completeEvent(long id) {
        requireAdmin();
        events.completeEvent(id);
        notifyObservers();
    }

    public void sendReminder(long id) {
        requireAdmin();
        events.sendReminder(id);
        notifyObservers();
    }

    public List<EventRegistration> registrationsFor(long eventId) {
        requireAdmin();
        return events.registrationsFor(eventId);
    }

    public void markAttended(long registrationId) {
        requireAdmin();
        events.markAttended(registrationId);
        notifyObservers();
    }

    public List<EventType> eventTypes() { return events.listEventTypes(); }

    // ================================================================ volunteers

    public List<Volunteer> listVolunteers() {
        requireAdmin();
        return volunteers.listVolunteers();
    }

    public Volunteer addVolunteer(Volunteer volunteer) {
        requireAdmin();
        Volunteer saved = volunteers.addVolunteer(volunteer);
        notifyObservers();
        return saved;
    }

    public void updateVolunteer(long id, Volunteer volunteer) {
        requireAdmin();
        volunteers.updateVolunteer(id, volunteer);
        notifyObservers();
    }

    public void deleteVolunteer(long id) {
        requireAdmin();
        volunteers.deleteVolunteer(id);
        notifyObservers();
    }

    /** Assigns a volunteer as an undoable command. */
    public VolunteerAssignment assignVolunteer(long volId, long eventId, String task) {
        requireAdmin();
        AssignVolunteerCommand cmd = new AssignVolunteerCommand(volunteers, volId, eventId, task);
        commands.run(cmd);
        notifyObservers();
        return cmd.getAssignment();
    }

    public List<VolunteerAssignment> assignmentsOf(long volId) {
        requireOwnVolunteer(volId);
        return volunteers.assignmentsOf(volId);
    }

    public List<VolunteerAssignment> assignmentsFor(long eventId) {
        requireAdmin();
        return volunteers.assignmentsFor(eventId);
    }

    public void logHours(long assignmentId, int hours) {
        requireAdmin();
        volunteers.logHours(assignmentId, hours);
        notifyObservers();
    }

    public Certificate certificate(long volId) {
        requireOwnVolunteer(volId);
        return volunteers.getCertificate(volId);
    }

    public Optional<Volunteer> myVolunteer() { return volunteers.volunteerForUser(requireUser().getId()); }

    /** A logged-in user signs up as a volunteer. */
    public Volunteer becomeVolunteer(String name, String phone, List<Skill> skills, List<EventType> preferences) {
        if (myVolunteer().isPresent()) {
            throw new IllegalStateException("You are already a volunteer.");
        }
        Volunteer v = new Volunteer(0, requireUser().getId(), name, phone, true);
        v.setSkills(skills);
        v.setPreferredTypes(preferences);
        Volunteer saved = volunteers.addVolunteer(v);
        notifyObservers();
        return saved;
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

    public List<Beneficiary> listBeneficiaries() {
        requireAdmin();
        return beneficiaries.listBeneficiaries();
    }

    public Beneficiary addBeneficiary(Beneficiary b) {
        requireAdmin();
        Beneficiary saved = beneficiaries.addBeneficiary(b);
        notifyObservers();
        return saved;
    }

    public void updateBeneficiary(long id, Beneficiary b) {
        requireAdmin();
        beneficiaries.updateBeneficiary(id, b);
        notifyObservers();
    }

    public void deleteBeneficiary(long id) {
        requireAdmin();
        beneficiaries.deleteBeneficiary(id);
        notifyObservers();
    }

    /** Records aid for one beneficiary as an undoable command. */
    public Distribution giveAid(long beneficiaryId, String item, int quantity) {
        requireAdmin();
        if (!beneficiaries.canReceive(beneficiaryId, item)) {
            throw new IllegalStateException("This beneficiary already received " + item + " in the last 30 days.");
        }
        RecordDistributionCommand cmd = new RecordDistributionCommand(beneficiaries, beneficiaryId, null, item, quantity);
        commands.run(cmd);
        notifyObservers();
        return cmd.getDistribution();
    }

    public void setPolicy(String name) {
        requireAdmin();
        beneficiaries.setPolicy(policyNamed(name));
        notifyObservers();
    }

    /** Who would get how many with this policy; nothing is saved (the screen shows it before Distribute). */
    public Map<Beneficiary, Integer> previewDistribution(String item, int quantity, String policyName) {
        requireAdmin();
        return beneficiaries.previewDistribution(item, quantity, policyNamed(policyName));
    }

    private DistributionPolicy policyNamed(String name) {
        for (DistributionPolicy p : beneficiaries.availablePolicies()) {
            if (p.getName().equalsIgnoreCase(name)) {
                return p;
            }
        }
        throw new IllegalArgumentException("Unknown policy: " + name);
    }

    public String policyName() { return beneficiaries.getPolicy().getName(); }

    public List<DistributionPolicy> policies() { return beneficiaries.availablePolicies(); }

    public List<Distribution> aidHistory(long beneficiaryId) {
        requireAdmin();
        return beneficiaries.history(beneficiaryId);
    }

    public ImpactNote addImpactNote(String program, String note, int rating) {
        requireAdmin();
        ImpactNote saved = beneficiaries.addImpactNote(program, note, rating);
        notifyObservers();
        return saved;
    }

    public String impactSummary() {
        requireAdmin();
        return beneficiaries.impactSummary();
    }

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

    public boolean canUndo() {
        requireAdmin();
        return commands.canUndo();
    }

    public String nextUndo() {
        requireAdmin();
        return commands.peek();
    }

    /** Everything that can be undone, newest first. */
    public List<String> undoHistory() {
        requireAdmin();
        return commands.describeAll();
    }

    // ================================================================ communication channel (Strategy at runtime)

    public void setChannel(String name) {
        requireAdmin();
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
