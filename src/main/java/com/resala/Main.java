package com.resala;

import com.resala.auth.AuthException;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SecurityContext;
import com.resala.auth.User;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.controller.BeneficiaryController;
import com.resala.controller.DonationController;
import com.resala.controller.EventController;
import com.resala.controller.PaymentController;
import com.resala.controller.VolunteerController;
import com.resala.core.DatabaseManager;
import com.resala.core.TransactionManager;
import com.resala.donation.Donation;
import com.resala.donation.DonationPaymentSettlement;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.event.EventRegistration;
import com.resala.event.EventService;
import com.resala.event.EventTypeService;
import com.resala.model.DonationType;
import com.resala.model.Donor;
import com.resala.model.Event;
import com.resala.notification.EmailStrategy;
import com.resala.notification.EventNotificationObserver;
import com.resala.notification.Notifier;
import com.resala.notification.ThankYouNotificationObserver;
import com.resala.payment.CashPaymentMethod;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import com.resala.payment.PaymentOutcome;
import com.resala.payment.PaymentService;
import com.resala.view.UiFactory;
import com.resala.view.console.ConsoleUiFactory;
import com.resala.volunteer.VolunteerService;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;
import java.util.UUID;

public class Main {

  public static void main(String[] args) {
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

    Scanner input = new Scanner(System.in);
    UiFactory uiFactory = new ConsoleUiFactory(input);
    boolean running = true;
    System.out.println("Welcome to Resala Charity System");

    while (running) {
      System.out.println("========================================");
      System.out.println("  Authentication");
      System.out.println("========================================");
      System.out.println("1) Login");
      System.out.println("2) Register");
      System.out.println("0) Exit");
      System.out.println("========================================");
      System.out.print("Choose an option: ");
      if (!input.hasNextLine()) break;
      String choice = input.nextLine().trim();

      switch (choice) {
        case "1" -> {
          User user = promptLogin(input, authService);
          if (user != null) {
            runSessionMenu(input, user, authService, uiFactory,
                donationController, eventController, beneficiaryController,
                volunteerController, paymentController);
          }
        }
        case "2" -> {
          User user = promptRegister(input, authService);
          if (user != null) {
            runSessionMenu(input, user, authService, uiFactory,
                donationController, eventController, beneficiaryController,
                volunteerController, paymentController);
          }
        }
        case "0" -> {
          System.out.println("Goodbye.");
          running = false;
        }
        default -> System.out.println("Invalid option.");
      }
    }

    authService.logout();
    database.close();
  }

  private static User promptLogin(Scanner input, AuthService authService) {
    System.out.print("Username: ");
    String username = input.nextLine().trim();
    System.out.print("Password: ");
    String password = input.nextLine();
    try {
      User user = authService.login(username, password);
      System.out.println("Logged in as " + user.getUsername() + " (" + user.getRole() + ")");
      return user;
    } catch (AuthException ex) {
      System.out.println("Login failed: " + ex.getMessage());
      return null;
    }
  }

  private static User promptRegister(Scanner input, AuthService authService) {
    System.out.print("Username: ");
    String username = input.nextLine().trim();
    System.out.print("Email: ");
    String email = input.nextLine().trim();
    System.out.print("Password: ");
    String password = input.nextLine();
    System.out.print("Role (USER/ADMIN, default USER): ");
    String roleText = input.nextLine().trim().toUpperCase();
    Role role;
    if (roleText.isEmpty() || "USER".equals(roleText)) {
      role = Role.USER;
    } else if ("ADMIN".equals(roleText)) {
      role = Role.ADMIN;
    } else {
      System.out.println("Invalid role. Use USER or ADMIN.");
      return null;
    }

    try {
      authService.register(username, email, password, role);
      User user = authService.login(username, password);
      System.out.println("Account created. Logged in as " + user.getUsername() + " (" + user.getRole() + ")");
      return user;
    } catch (AuthException | IllegalArgumentException ex) {
      System.out.println("Registration failed: " + ex.getMessage());
      return null;
    }
  }

  private static void runSessionMenu(
      Scanner input,
      User currentUser,
      AuthService authService,
      UiFactory uiFactory,
      DonationController donationController,
      EventController eventController,
      BeneficiaryController beneficiaryController,
      VolunteerController volunteerController,
      PaymentController paymentController) {
    if (currentUser.getRole() == Role.ADMIN) {
      runAdminMenu(input, authService, uiFactory,
          donationController, eventController, beneficiaryController,
          volunteerController, paymentController);
    } else {
      runUserMenu(input, authService, donationController, eventController, paymentController);
    }
  }

  private static void runAdminMenu(
      Scanner input,
      AuthService authService,
      UiFactory uiFactory,
      DonationController donationController,
      EventController eventController,
      BeneficiaryController beneficiaryController,
      VolunteerController volunteerController,
      PaymentController paymentController) {
    boolean active = true;
    while (active) {
      User current = SecurityContext.getInstance().getCurrentUser();
      System.out.println("========================================");
      System.out.println("  Admin Menu (" + (current != null ? current.getUsername() : "admin") + ")");
      System.out.println("========================================");
      System.out.println("1) Donation Management");
      System.out.println("2) Event Management");
      System.out.println("3) Beneficiary Management");
      System.out.println("4) Volunteer Management");
      System.out.println("5) Payments Overview");
      System.out.println("6) User Management");
      System.out.println("0) Logout");
      System.out.println("========================================");
      System.out.print("Choose a module: ");
      if (!input.hasNextLine()) break;
      String choice = input.nextLine().trim();

      switch (choice) {
        case "1" -> uiFactory.createDonationView(donationController, paymentController).start();
        case "2" -> uiFactory.createEventView(eventController).start();
        case "3" -> uiFactory.createBeneficiaryView(beneficiaryController).start();
        case "4" -> uiFactory.createVolunteerView(volunteerController).start();
        case "5" -> showPaymentsOverview(paymentController);
        case "6" -> runUserManagementMenu(input, authService);
        case "0" -> {
          authService.logout();
          System.out.println("Logged out.");
          active = false;
        }
        default -> System.out.println("Invalid option.");
      }
    }
  }

  private static void runUserMenu(
      Scanner input,
      AuthService authService,
      DonationController donationController,
      EventController eventController,
      PaymentController paymentController) {
    boolean active = true;
    while (active) {
      User current = SecurityContext.getInstance().getCurrentUser();
      System.out.println("========================================");
      System.out.println("  Member Menu (" + (current != null ? current.getUsername() : "user") + ")");
      System.out.println("========================================");
      System.out.println("1) Make a Donation");
      System.out.println("2) Events (View & Register)");
      System.out.println("3) Profile & Password");
      System.out.println("0) Logout");
      System.out.println("========================================");
      System.out.print("Choose an option: ");
      if (!input.hasNextLine()) break;
      String choice = input.nextLine().trim();

      switch (choice) {
        case "1" -> handleMemberDonation(input, donationController, paymentController);
        case "2" -> handleMemberEvents(input, eventController);
        case "3" -> handleProfileMenu(input, authService);
        case "0" -> {
          authService.logout();
          System.out.println("Logged out.");
          active = false;
        }
        default -> System.out.println("Invalid option.");
      }
    }
  }

  private static void showPaymentsOverview(PaymentController paymentController) {
    try {
      List<Payment> payments = paymentController.listPayments();
      if (payments.isEmpty()) {
        System.out.println("No payments found.");
        return;
      }
      for (Payment p : payments) {
        System.out.printf("#%d | %s | %.2f %s | %s%n",
            p.getId(), p.getStatus(), p.getAmountMinor() / 100.0, p.getCurrency(), p.getCreatedAt());
      }
    } catch (Exception ex) {
      System.out.println("Error: " + ex.getMessage());
    }
  }

  private static void runUserManagementMenu(Scanner input, AuthService authService) {
    boolean inMenu = true;
    while (inMenu) {
      System.out.println("----------------------------------------");
      System.out.println("  User Management");
      System.out.println("1) List Users");
      System.out.println("2) Create User");
      System.out.println("3) Enable / Disable User");
      System.out.println("4) Change Own Password");
      System.out.println("0) Back");
      System.out.print("Choose: ");
      if (!input.hasNextLine()) break;
      String choice = input.nextLine().trim();
      switch (choice) {
        case "1" -> {
          for (User u : authService.listUsers()) {
            System.out.printf("#%d | %-14s | %-24s | %-5s | %s%n",
                u.getId(), u.getUsername(), u.getEmail(), u.getRole(), u.isActive() ? "Active" : "Disabled");
          }
        }
        case "2" -> {
          System.out.print("Username: ");
          String username = input.nextLine().trim();
          System.out.print("Email: ");
          String email = input.nextLine().trim();
          System.out.print("Password: ");
          String password = input.nextLine();
          System.out.print("Role (USER/ADMIN): ");
          String roleText = input.nextLine().trim().toUpperCase();
          try {
            User created = authService.register(username, email, password, Role.valueOf(roleText));
            System.out.println("Created user #" + created.getId() + " (" + created.getUsername() + ")");
          } catch (Exception ex) {
            System.out.println("Error: " + ex.getMessage());
          }
        }
        case "3" -> {
          try {
            System.out.print("User ID: ");
            long id = Long.parseLong(input.nextLine().trim());
            User current = SecurityContext.getInstance().getCurrentUser();
            if (current != null && current.getId() == id) {
              System.out.println("Cannot disable your own signed-in account.");
              break;
            }
            System.out.print("Active (true/false): ");
            boolean active = Boolean.parseBoolean(input.nextLine().trim());
            authService.setUserActive(id, active);
            System.out.println("Updated user #" + id + " active=" + active);
          } catch (Exception ex) {
            System.out.println("Error: " + ex.getMessage());
          }
        }
        case "4" -> promptChangePassword(input, authService);
        case "0" -> inMenu = false;
        default -> System.out.println("Invalid option.");
      }
    }
  }

  private static void handleMemberEvents(Scanner input, EventController eventController) {
    try {
      List<Event> events = eventController.listEvents();
      if (events.isEmpty()) {
        System.out.println("No events available.");
        return;
      }
      for (Event e : events) {
        System.out.printf("#%d | %-24s | %s | %s | %d seats%n",
            e.getId(), e.getTitle(), e.getDate(), e.getStatus(), e.getCapacity());
      }
      System.out.print("Enter Event ID to register (or blank to go back): ");
      String rawId = input.nextLine().trim();
      if (rawId.isEmpty()) return;

      long eventId = Long.parseLong(rawId);
      User current = SecurityContext.getInstance().getCurrentUser();
      System.out.print("Attendee name [" + (current != null ? current.getUsername() : "") + "]: ");
      String name = input.nextLine().trim();
      if (name.isEmpty() && current != null) name = current.getUsername();

      System.out.print("Email [" + (current != null ? current.getEmail() : "") + "]: ");
      String email = input.nextLine().trim();
      if (email.isEmpty() && current != null) email = current.getEmail();

      EventRegistration reg = eventController.register(eventId, name, email.isBlank() ? null : email);
      System.out.println("Registered! Ticket reference: " + reg.getTicketRef());
    } catch (Exception ex) {
      System.out.println("Error: " + ex.getMessage());
    }
  }

  private static void handleMemberDonation(
      Scanner input,
      DonationController donationController,
      PaymentController paymentController) {
    try {
      User current = SecurityContext.getInstance().getCurrentUser();
      String defaultName = current != null ? current.getUsername() : "";
      String defaultEmail = current != null ? current.getEmail() : "";

      System.out.print("Your name [" + defaultName + "]: ");
      String name = input.nextLine().trim();
      if (name.isEmpty()) name = defaultName;

      System.out.print("Your email [" + defaultEmail + "]: ");
      String email = input.nextLine().trim();
      if (email.isEmpty()) email = defaultEmail;

      Donor donor = null;
      if (!email.isBlank()) {
        for (Donor d : donationController.findDonors(email)) {
          if (d.getEmail() != null && d.getEmail().equalsIgnoreCase(email)) {
            donor = d;
            break;
          }
        }
      }
      if (donor == null) {
        donor = donationController.saveDonor(new Donor(0L, name, Donor.Type.INDIVIDUAL, email, null));
      }

      System.out.print("Donation type (ONLINE / CHECK / IN_KIND): ");
      DonationType type = DonationType.valueOf(input.nextLine().trim().toUpperCase());

      if (type == DonationType.ONLINE) {
        System.out.print("Amount in EGP (e.g. 100.00): ");
        long amountMinor = new BigDecimal(input.nextLine().trim()).movePointRight(2).longValueExact();
        PaymentMethod method = new CashPaymentMethod();
        PaymentOutcome outcome = paymentController.payDonation(
            donor.getId(), amountMinor, method, null, UUID.randomUUID().toString(), "Console donation"
        );
        if (outcome.isPaid()) {
          System.out.println("Payment approved! Donation #" + outcome.referenceId());
          System.out.println(donationController.receipt(outcome.referenceId()));
        } else {
          System.out.println("Payment not completed: " + outcome.message());
        }
      } else if (type == DonationType.CHECK) {
        System.out.print("Amount in EGP: ");
        long amountMinor = new BigDecimal(input.nextLine().trim()).movePointRight(2).longValueExact();
        System.out.print("Check reference (optional): ");
        String ref = input.nextLine().trim();
        Donation d = donationController.recordDonation(new DonationRequest(
            donor.getId(), DonationType.CHECK, amountMinor, null, null, null,
            ref.isEmpty() ? null : ref, LocalDate.now(), null
        ));
        System.out.println(donationController.receipt(d.getId()));
      } else {
        System.out.print("Item description: ");
        String item = input.nextLine().trim();
        System.out.print("Quantity: ");
        int qty = Integer.parseInt(input.nextLine().trim());
        Donation d = donationController.recordDonation(new DonationRequest(
            donor.getId(), DonationType.IN_KIND, 0L, item, qty, null, null, LocalDate.now(), null
        ));
        System.out.println(donationController.receipt(d.getId()));
      }
    } catch (Exception ex) {
      System.out.println("Error: " + ex.getMessage());
    }
  }

  private static void handleProfileMenu(Scanner input, AuthService authService) {
    User current = SecurityContext.getInstance().getCurrentUser();
    if (current == null) return;
    System.out.println("----------------------------------------");
    System.out.println("Username: " + current.getUsername());
    System.out.println("Email:    " + current.getEmail());
    System.out.println("Role:     " + current.getRole());
    System.out.println("Created:  " + current.getCreatedAt());
    System.out.println("----------------------------------------");
    System.out.print("Change password? (y/N): ");
    String ans = input.nextLine().trim();
    if (ans.equalsIgnoreCase("y")) {
      promptChangePassword(input, authService);
    }
  }

  private static void promptChangePassword(Scanner input, AuthService authService) {
    User current = SecurityContext.getInstance().getCurrentUser();
    if (current == null) return;
    System.out.print("Current password: ");
    String oldPass = input.nextLine();
    System.out.print("New password: ");
    String newPass = input.nextLine();
    try {
      authService.changePassword(current.getId(), oldPass, newPass);
      System.out.println("Password updated.");
    } catch (Exception ex) {
      System.out.println("Error: " + ex.getMessage());
    }
  }
}
