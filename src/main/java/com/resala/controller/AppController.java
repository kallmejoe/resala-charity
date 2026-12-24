package com.resala.controller;

import com.resala.admin.AdminService;
import com.resala.auth.AuthService;
import com.resala.auth.SessionManager;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.command.CommandManager;
import com.resala.donation.DonationFacade;
import com.resala.donation.DonationService;
import com.resala.event.AttendeeNotificationObserver;
import com.resala.event.LogObserver;
import com.resala.event.EventService;
import com.resala.gui.ModelObserver;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.PaymentService;
import com.resala.volunteer.VolunteerService;

import java.sql.Connection;

// mvc: creates the app once and gives the views their controllers
// the views only get the proxies, so they cannot skip the access checks
public class AppController {

    private final ModelSubject model = new ModelSubject();
    private final AccountActions account;
    private final AdminActions admin;
    private final DonationActions donations;
    private final EventActions events;
    private final VolunteerActions volunteers;
    private final BeneficiaryActions beneficiaries;
    private final ReportActions reports;

    // the services, then the observers, then the controllers
    public AppController(Connection conn) {
        SessionManager session = new SessionManager();
        AuthService auth = new AuthService(conn, session);
        EmailStrategy emailStrategy = new EmailStrategy();
        Notifier notifier = new Notifier(conn, emailStrategy);
        DonationService donationService = new DonationService(conn, notifier);
        PaymentService paymentService = new PaymentService(conn, new FakePaymentGatewayAdapter(new FakePaymentProvider()), donationService);
        EventService eventService = new EventService(conn);
        new AttendeeNotificationObserver(eventService, notifier, conn);
        new LogObserver(eventService, conn, session);
        VolunteerService volunteerService = new VolunteerService(conn, eventService);
        BeneficiaryService beneficiaryService = new BeneficiaryService(conn);
        AdminService adminService = new AdminService(conn, session);

        // command pattern: the volunteers page and the beneficiaries page each have their own undo list
        CommandManager volunteerCommands = new CommandManager();
        CommandManager aidCommands = new CommandManager();

        account = new AccountControllerProxy(
            new AccountController(auth, notifier, model, volunteerCommands, aidCommands), session);
        admin = new AdminControllerProxy(
            new AdminController(adminService, auth, notifier, emailStrategy, model), session);
        donations = new DonationControllerProxy(
            new DonationController(new DonationFacade(donationService, paymentService), session, model), session);
        events = new EventControllerProxy(
            new EventController(eventService, notifier, session, model), session);
        volunteers = new VolunteerControllerProxy(
            new VolunteerController(volunteerService, volunteerCommands, session, model), session);
        beneficiaries = new BeneficiaryControllerProxy(
            new BeneficiaryController(beneficiaryService, aidCommands, model), session);
        reports = new ReportControllerProxy(
            new ReportController(donationService, volunteerService, beneficiaryService), session);
    }

    public AccountActions account() {
        return account;
    }

    public AdminActions admin() {
        return admin;
    }

    public DonationActions donations() {
        return donations;
    }

    public EventActions events() {
        return events;
    }

    public VolunteerActions volunteers() {
        return volunteers;
    }

    public BeneficiaryActions beneficiaries() {
        return beneficiaries;
    }

    public ReportActions reports() {
        return reports;
    }

    public void registerObserver(ModelObserver o) {
        model.registerObserver(o);
    }
}
