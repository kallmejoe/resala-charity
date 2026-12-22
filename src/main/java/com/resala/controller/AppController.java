package com.resala.controller;

import com.resala.admin.AdminService;
import com.resala.auth.AuthService;
import com.resala.auth.SessionManager;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.donation.DonationFacade;
import com.resala.donation.DonationService;
import com.resala.event.AttendeeNotificationObserver;
import com.resala.event.AuditObserver;
import com.resala.event.EventService;
import com.resala.gui.ModelObserver;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.PaymentService;
import com.resala.volunteer.VolunteerService;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// mvc: every action from the gui comes here first, and goes to the controller that owns it
// each controller sits behind a proxy that checks who is logged in
public class AppController implements Controller {

    private final Map<String, Controller> routes = new HashMap<>();
    private final ModelSubject model = new ModelSubject();
    private final VolunteerController volunteerController;
    private final BeneficiaryController beneficiaryController;

    // builds the app once: the services, the observers and the controllers
    public AppController(Connection conn) {
        SessionManager session = new SessionManager();
        AuthService auth = new AuthService(conn, session);
        EmailStrategy emailStrategy = new EmailStrategy();
        Notifier notifier = new Notifier(conn, emailStrategy);
        DonationService donations = new DonationService(conn, notifier);
        PaymentService payments = new PaymentService(conn, new FakePaymentGatewayAdapter(new FakePaymentProvider()), donations);
        EventService events = new EventService(conn);
        new AttendeeNotificationObserver(events, notifier, conn);
        new AuditObserver(events, conn, session);
        VolunteerService volunteers = new VolunteerService(conn, events);
        BeneficiaryService beneficiaries = new BeneficiaryService(conn);
        AdminService admin = new AdminService(conn, session);

        volunteerController = new VolunteerController(volunteers, session, model);
        beneficiaryController = new BeneficiaryController(beneficiaries, model);

        route(AccountController.ACTIONS, new ControllerProxy(new AccountController(auth, notifier, model),
            session, List.of(), AccountController.NO_LOGIN_NEEDED));
        route(AdminController.ACTIONS, new ControllerProxy(new AdminController(admin, auth, notifier, emailStrategy, model),
            session, AdminController.ADMIN_ONLY, List.of()));
        route(DonationController.ACTIONS, new ControllerProxy(
            new DonationController(new DonationFacade(donations, payments), session, model),
            session, DonationController.ADMIN_ONLY, List.of()));
        route(EventController.ACTIONS, new ControllerProxy(new EventController(events, notifier, session, model),
            session, EventController.ADMIN_ONLY, List.of()));
        route(VolunteerController.ACTIONS, new ControllerProxy(volunteerController,
            session, VolunteerController.ADMIN_ONLY, List.of()));
        route(BeneficiaryController.ACTIONS, new ControllerProxy(beneficiaryController,
            session, BeneficiaryController.ADMIN_ONLY, List.of()));
        route(ReportController.ACTIONS, new ControllerProxy(new ReportController(donations, volunteers, beneficiaries),
            session, ReportController.ADMIN_ONLY, List.of()));
    }

    @Override
    public Object handle(String action, Map<String, Object> input) {
        Controller controller = routes.get(action);
        if (controller == null) {
            throw new IllegalArgumentException("Unknown action: " + action);
        }
        Map<String, Object> in = input;
        if (in == null) {
            in = new HashMap<>();
        }
        Object result = controller.handle(action, in);
        // a new login starts with empty undo lists, so no one undoes someone else's work
        if (action.equals("login") || action.equals("logout")) {
            volunteerController.clearUndo();
            beneficiaryController.clearUndo();
        }
        return result;
    }

    public void registerObserver(ModelObserver o) {
        model.registerObserver(o);
    }

    private void route(List<String> actions, Controller controller) {
        for (String action : actions) {
            if (routes.containsKey(action)) {
                throw new IllegalStateException("Two controllers handle the action " + action + ".");
            }
            routes.put(action, controller);
        }
    }
}
