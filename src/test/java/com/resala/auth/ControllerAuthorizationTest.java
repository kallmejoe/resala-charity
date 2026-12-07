package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.controller.BeneficiaryController;
import com.resala.controller.DonationController;
import com.resala.controller.EventController;
import com.resala.controller.PaymentController;
import com.resala.controller.VolunteerController;
import com.resala.core.TransactionManager;
import com.resala.donation.Donation;
import com.resala.donation.DonationFilter;
import com.resala.donation.DonationPaymentSettlement;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.event.EventTypeService;
import com.resala.model.Beneficiary;
import com.resala.model.DonationType;
import com.resala.model.Donor;
import com.resala.model.Event;
import com.resala.model.Volunteer;
import com.resala.payment.CashPaymentMethod;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.PaymentOutcome;
import com.resala.payment.PaymentService;
import com.resala.volunteer.VolunteerService;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ControllerAuthorizationTest {

    private Connection conn;
    private AuthService authService;
    private DonationController donationController;
    private EventController eventController;
    private BeneficiaryController beneficiaryController;
    private VolunteerController volunteerController;
    private PaymentController paymentController;

    @BeforeEach
    void setUp() throws Exception {
        SecurityContext.getInstance().clear();
        conn = DriverManager.getConnection("jdbc:sqlite::memory:");
        runSchema(conn);

        authService = new AuthService(conn);
        DonationService donationService = new DonationService(conn, conn, conn);
        donationController = new DonationController(donationService);

        PaymentService paymentService = new PaymentService(
            conn,
            new FakePaymentGatewayAdapter(new FakePaymentProvider()),
            new TransactionManager(conn),
            new DonationPaymentSettlement(donationService)
        );
        paymentController = new PaymentController(paymentService);

        EventService eventService = new EventService(conn, conn);
        VolunteerService volunteerService = new VolunteerService(conn);
        volunteerController = new VolunteerController(volunteerService);
        eventController = new EventController(eventService, new EventTypeService(conn), volunteerService);

        beneficiaryController = new BeneficiaryController(new BeneficiaryService(conn));
    }

    @AfterEach
    void tearDown() throws Exception {
        SecurityContext.getInstance().clear();
        if (conn != null && !conn.isClosed()) {
            conn.close();
        }
    }

    @Test
    void unauthenticatedCallsAreDenied() {
        assertDenied(() -> eventController.listEvents());
        assertDenied(() -> donationController.findDonations(new DonationFilter(null, null, null, null)));
        assertDenied(() -> beneficiaryController.listBeneficiaries());
        assertDenied(() -> volunteerController.listVolunteers());
        assertDenied(() -> paymentController.listPayments());
    }

    @Test
    void standardUserCanPerformAllowedActionsAndIsDeniedAdminActions() {
        // Seed an open event as admin first
        authService.login("admin", "admin");
        Event created = eventController.create(new EventRequest("Food Drive", 1, LocalDate.now().plusDays(5), 20, 3, "Help pack boxes"));
        eventController.open(created.getId());
        authService.logout();

        // Register and sign in as standard USER
        authService.register("member", "member@resala.local", "pass123", Role.USER);
        authService.login("member", "pass123");

        // Allowed USER actions
        assertEquals(1, eventController.listEvents().size());
        assertFalse(eventController.listEventTypes().isEmpty());
        EventRegistration reg = eventController.register(created.getId(), "Member One", "member@resala.local");
        assertNotNull(reg.getTicketRef());

        Donor donor = donationController.saveDonor(new Donor(0L, "Member One", Donor.Type.INDIVIDUAL, "member@resala.local", null));
        assertTrue(donor.getId() > 0);
        Donation donation = donationController.recordDonation(new DonationRequest(
            donor.getId(), DonationType.CHECK, 10000L, null, null, null, "CHK-1", LocalDate.now(), null
        ));
        assertNotNull(donationController.receipt(donation.getId()));

        assertFalse(paymentController.availableMethods().isEmpty());
        PaymentOutcome outcome = paymentController.payDonation(
            donor.getId(), 5001L, new CashPaymentMethod(), null, "idem-user-1", "test"
        );
        assertTrue(outcome.isPaid());
        assertNotNull(paymentController.getPayment(outcome.paymentId()));

        // User-scoped donation history returns own donations only
        assertEquals(2, donationController.getMyDonations().size());

        // User-scoped volunteering application and history
        assertFalse(volunteerController.listSkills().isEmpty());
        assertEquals(1, volunteerController.listOpenEvents().size());
        int skillId = volunteerController.listSkills().get(0).getId();
        Volunteer vol = volunteerController.submitMyVolunteerApplication("Member One", "01012345678", skillId, (int) created.getId());
        assertTrue(vol.getId() > 0);
        assertTrue(volunteerController.getMyVolunteerProfile().isPresent());
        assertEquals(1, volunteerController.getMyVolunteerSkills().size());
        assertEquals(1, volunteerController.getMyVolunteeringHistory().size());

        // Denied ADMIN-only actions
        assertDenied(() -> eventController.create(new EventRequest("Blocked", 1, LocalDate.now().plusDays(2), 10, 1, null)));
        assertDenied(() -> eventController.close(created.getId()));
        assertDenied(() -> eventController.delete(created.getId()));
        assertDenied(() -> eventController.checkIn(reg.getId()));
        assertDenied(() -> eventController.createEventType("Private"));

        assertDenied(() -> donationController.findDonations(new DonationFilter(null, null, null, null)));
        assertDenied(() -> donationController.deleteDonation(donation.getId()));
        assertDenied(() -> donationController.archiveDonor(donor.getId()));
        assertDenied(() -> donationController.saveDonor(donor)); // updating existing donor requires ADMIN
        assertDenied(() -> donationController.yearlyStatement(donor.getId(), LocalDate.now().getYear()));

        assertDenied(() -> beneficiaryController.listBeneficiaries());
        assertDenied(() -> beneficiaryController.add(new Beneficiary(0L, "Family A", null, 3, 1, Beneficiary.Status.ACTIVE, null)));

        assertDenied(() -> volunteerController.listVolunteers());
        assertDenied(() -> volunteerController.create(new Volunteer("Vol A", null, null, true)));

        assertDenied(() -> paymentController.listPayments());
    }

    @Test
    void adminHasFullAccessAcrossControllers() {
        authService.login("admin", "admin");

        Event event = eventController.create(new EventRequest("Admin Event", 1, LocalDate.now().plusDays(3), 15, 2, "desc"));
        assertNotNull(eventController.open(event.getId()));
        assertNotNull(eventController.close(event.getId()));

        assertNotNull(donationController.findDonations(new DonationFilter(null, null, null, null)));
        assertNotNull(beneficiaryController.listBeneficiaries());
        assertNotNull(volunteerController.listVolunteers());
        assertNotNull(paymentController.listPayments());
    }

    private static void assertDenied(Runnable action) {
        AuthException ex = assertThrows(AuthException.class, action::run);
        assertEquals(AuthError.ACCESS_DENIED, ex.error());
    }

    private void runSchema(Connection conn) throws Exception {
        String script;
        try (InputStream in = getClass().getResourceAsStream("/schema.sql")) {
            assertNotNull(in, "/schema.sql not found on classpath");
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (String sql : script.replaceAll("(?m)--.*$", "").split(";")) {
            if (sql.isBlank()) continue;
            try (Statement st = conn.createStatement()) {
                st.execute(sql.trim());
            }
        }
    }
}
