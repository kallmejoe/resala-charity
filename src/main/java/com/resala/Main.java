package com.resala;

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
import com.resala.view.UiFactory;
import com.resala.view.console.ConsoleUiFactory;
import com.resala.volunteer.VolunteerService;
import java.sql.Connection;
import java.util.Scanner;

public class Main {

  public static void main(String[] args) {
    DatabaseManager database = DatabaseManager.getInstance();
    Connection conn = database.getConnection();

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

    Scanner input = new Scanner(System.in);
    UiFactory uiFactory = new ConsoleUiFactory(input);
    boolean running = true;
    System.out.println("Welcome to Resala Charity System");

    while (running) {
      System.out.println("========================================");
      System.out.println("  Main Menu");
      System.out.println("========================================");
      System.out.println("1) Donation Management");
      System.out.println("2) Event Management");
      System.out.println("3) Beneficiary Management");
      System.out.println("4) Volunteer Management");
      System.out.println("0) Exit");
      System.out.println("========================================");
      System.out.print("Choose a module: ");
      String choice = input.nextLine().trim();

      switch (choice) {
        case "1" -> uiFactory.createDonationView(donationController, paymentController).start();
        case "2" -> uiFactory.createEventView(eventController).start();
        case "3" -> uiFactory.createBeneficiaryView(beneficiaryController).start();
        case "4" -> uiFactory.createVolunteerView(volunteerController).start();
        case "0" -> {
          System.out.println("Goodbye.");
          running = false;
        }
        default  -> System.out.println("Invalid option.");
      }
    }

    database.close();
  }
}
