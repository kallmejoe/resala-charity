package com.resala.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.resala.controller.PaymentController;
import com.resala.donation.Donation;
import com.resala.donation.DonationPaymentSettlement;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.model.DonationType;
import com.resala.model.Donor;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentDonationIntegrationTest {

  @Test
  void recordsDonationOnlyWhenSuppliedPaymentIsPaidAndMatches() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Donor donor = saveDonor(conn, new Donor(0, "Donor", Donor.Type.INDIVIDUAL, null, null, true));
      DonationService service = new DonationService(conn, conn, conn);

      Payment pending = Payment.createPending(
          "DONOR", donor.getId(), 50.0, "EGP", new CashPaymentMethod(), null);
      pending.setId(1L);

      DonationRequest request = new DonationRequest(
          donor.getId(), DonationType.ONLINE, 5_000L, null, null, null,
          "PAY-1", LocalDate.now(), null);
      assertThrows(IllegalArgumentException.class, () -> service.recordConfirmed(request, pending));

      pending.markPaid("NONE", 0L);

      Donation donation = service.recordConfirmed(request, pending);
      assertEquals(5_000L, donation.getAmountMinor());
    }
  }

  @Test
  void paymentServiceSettlesOnlineDonationAfterGatewayApproval() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Donor donor = saveDonor(conn, new Donor(0, "Donor", Donor.Type.INDIVIDUAL, null, null, true));
      DonationService donations = new DonationService(conn, conn, conn);
      List<Donation> notified = new ArrayList<>();
      donations.addObserver((donation, donor1) -> notified.add(donation));

      PaymentService service = new PaymentService(
          conn,
          new FakePaymentGatewayAdapter(new FakePaymentProvider(0)),
          new DonationPaymentSettlement(donations));

      PaymentOutcome outcome = service.pay(
          "DONOR",
          donor.getId(),
          new PaymentCommand(50.01, "EGP", new CardPaymentMethod(), "tok_card_4242", "Online donation"),
          null);

      assertTrue(outcome.isPaid());
      assertNotNull(outcome.referenceId());
      Donation donation = donations.getDonation(outcome.referenceId());
      assertEquals(5_001L, donation.getAmountMinor());
      assertEquals(DonationType.ONLINE, donation.getType());
      assertEquals("PAY-" + outcome.paymentId(), donation.getReferenceNumber());
      assertEquals(1, notified.size());
      assertEquals(donation.getId(), notified.get(0).getId());

      Payment stored = service.get(outcome.paymentId());
      assertEquals(PaymentStatus.PAID, stored.getStatus());
      assertEquals(50.01, stored.getAmount(), 0.0001);
      assertEquals(1.38, stored.getFee(), 0.0001);
      assertEquals("CARD", stored.getPaymentMethod().code());
      assertEquals("DONATION", stored.getReferenceType());
      assertEquals(donation.getId(), stored.getReferenceId());
    }
  }

  @Test
  void failedSettlementLeavesPaymentFailedWithoutSavingADonation() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Donor archived = saveDonor(conn, new Donor(0, "Archived", Donor.Type.INDIVIDUAL, null, null, true));
      DonationService donations = new DonationService(conn, conn, conn);
      donations.archiveDonor(archived.getId());

      PaymentService service = new PaymentService(
          conn,
          new FakePaymentGatewayAdapter(new FakePaymentProvider(0)),
          new DonationPaymentSettlement(donations));

      PaymentOutcome outcome = service.pay(
          "DONOR",
          archived.getId(),
          new PaymentCommand(50.01, "EGP", new CashPaymentMethod(), null, "Online donation"),
          null);

      assertEquals(PaymentStatus.FAILED, outcome.status());
      assertEquals(PaymentError.PERSISTENCE_FAILURE, outcome.error());
      assertTrue(donations.findDonations(new com.resala.donation.DonationFilter(null, null, null, null)).isEmpty());
    }
  }

  @Test
  void paymentControllerDrivesOnlineDonationPaymentEndToEnd() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Donor donor = saveDonor(conn, new Donor(0, "Controller Donor", Donor.Type.INDIVIDUAL, null, null, true));
      DonationService donations = new DonationService(conn, conn, conn);
      PaymentService payments = new PaymentService(
          conn,
          new FakePaymentGatewayAdapter(new FakePaymentProvider(0)),
          new DonationPaymentSettlement(donations));
      PaymentController controller = new PaymentController(payments);

      assertEquals(3, controller.availableMethods().size());
      PaymentMethod wallet = controller.availableMethods().stream()
          .filter(m -> "WALLET".equals(m.code()))
          .findFirst()
          .orElseThrow();

      PaymentOutcome outcome = controller.payDonation(
          donor.getId(), 100.01, wallet, "tok_wallet_5678", "Via controller");

      assertTrue(outcome.isPaid());
      Payment stored = controller.getPayment(outcome.paymentId());
      assertEquals("WALLET", stored.getPaymentMethod().code());
      assertEquals(1.50, stored.getFee(), 0.0001);
      assertEquals(1, controller.listPayments().size());
      assertEquals(10_001L, donations.getDonation(outcome.referenceId()).getAmountMinor());
    }
  }

  private void runSchema(Connection conn) throws Exception {
    String script;
    try (InputStream in = getClass().getResourceAsStream("/schema.sql")) {
      script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    for (String sql : script.replaceAll("(?m)--.*$", "").split(";")) {
      if (sql.isBlank()) continue;
      try (Statement st = conn.createStatement()) {
        st.execute(sql.trim());
      }
    }
  }

  private Donor saveDonor(Connection conn, Donor donor) throws SQLException {
    try (PreparedStatement ps = conn.prepareStatement(
        "INSERT INTO donors (name, type, email, phone, active) VALUES (?, ?, ?, ?, ?)",
        new String[]{"id"})) {
      ps.setString(1, donor.getName());
      ps.setString(2, donor.getType().name());
      ps.setString(3, donor.getEmail());
      ps.setString(4, donor.getPhone());
      ps.setInt(5, donor.isActive() ? 1 : 0);
      ps.executeUpdate();
      try (ResultSet keys = ps.getGeneratedKeys()) {
        if (keys.next()) {
          donor.setId(keys.getLong(1));
        }
      }
      return donor;
    }
  }
}
