package com.resala.gui;

import com.resala.auth.AuthService;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.controller.BeneficiaryController;
import com.resala.controller.DonationController;
import com.resala.controller.EventController;
import com.resala.controller.PaymentController;
import com.resala.controller.VolunteerController;
import com.resala.core.DatabaseManager;
import com.resala.core.TransactionManager;
import com.resala.donation.DonationPaymentSettlement;
import com.resala.donation.DonationService;
import com.resala.event.EventService;
import com.resala.event.EventTypeService;
import com.resala.notification.EmailStrategy;
import com.resala.notification.EventNotificationObserver;
import com.resala.notification.Notifier;
import com.resala.notification.ThankYouNotificationObserver;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.PaymentService;
import com.resala.volunteer.VolunteerService;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.sql.Connection;

public record GuiServices(
    AuthService authService,
    DonationController donationController,
    EventController eventController,
    VolunteerController volunteerController,
    PaymentController paymentController,
    PaymentService paymentService,
    DonationService donationService,
    EventService eventService,
    BeneficiaryController beneficiaryController,
    Notifier notifier
) {
    public static GuiServices initialize() {
        DatabaseManager database = DatabaseManager.getInstance();
        Connection conn = database.getConnection();

        AuthService authService = new AuthService(conn);
        Notifier notifier = new Notifier(new EmailStrategy());

        DonationService donationService = new DonationService(conn, conn, conn);
        donationService.addObserver(new ThankYouNotificationObserver(notifier));
        DonationController donationController = new DonationController(donationService);

        PaymentService paymentService = new PaymentService(
            conn,
            new FakePaymentGatewayAdapter(new FakePaymentProvider()),
            new TransactionManager(conn),
            new DonationPaymentSettlement(donationService)
        );
        PaymentController paymentController = new PaymentController(paymentService);

        EventService eventService = new EventService(conn, conn);
        eventService.addObserver(new EventNotificationObserver(conn, notifier));
        EventTypeService eventTypeService = new EventTypeService(conn);

        VolunteerService volunteerService = new VolunteerService(conn);
        VolunteerController volunteerController = new VolunteerController(volunteerService);
        EventController eventController = new EventController(
            eventService,
            eventTypeService,
            volunteerService
        );

        BeneficiaryService beneficiaryService = new BeneficiaryService(conn);
        BeneficiaryController beneficiaryController = new BeneficiaryController(beneficiaryService);

        return new GuiServices(
            authService,
            donationController,
            eventController,
            volunteerController,
            paymentController,
            paymentService,
            donationService,
            eventService,
            beneficiaryController,
            notifier
        );
    }

    public static void applyAppIcons(Stage stage) {
        if (!stage.getIcons().isEmpty()) {
            return;
        }
        try {
            var icon256 = GuiServices.class.getResourceAsStream("/app-icon.png");
            if (icon256 != null) {
                stage.getIcons().add(new Image(icon256));
            }
            var icon32 = GuiServices.class.getResourceAsStream("/app-icon-32.png");
            if (icon32 != null) {
                stage.getIcons().add(new Image(icon32));
            }
        } catch (Exception ignored) {}
    }
}
