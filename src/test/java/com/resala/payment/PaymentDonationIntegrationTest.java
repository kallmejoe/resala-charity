package com.resala.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.resala.core.TransactionManager;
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
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PaymentDonationIntegrationTest {

  @Test
  void recordsDonationOnlyWhenStoredPaymentIsPaidAndMatches() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Donor donor = new Donor(0, "Donor", Donor.Type.INDIVIDUAL, null, null, true);
      donor = saveDonor(conn, donor);

      savePayment(conn, "ref-1", donor.getId(), 5_000L, PaymentStatus.PENDING.name());
      DonationService service = new DonationService(conn, conn, conn);

      DonationRequest request = new DonationRequest(
          donor.getId(), DonationType.ONLINE, 5_000L, null, null, null,
          "ref-1", LocalDate.now(), null);
      assertThrows(IllegalArgumentException.class, () -> service.record(request));

      markPaymentPaid(conn, "ref-1", 1L);

      Donation donation = service.record(request);
      assertEquals(5_000L, donation.getAmountMinor());
    }
  }

  @Test
  void paymentServiceSettlesOnlineDonationAfterGatewayApproval() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Donor donor = saveDonor(conn,
          new Donor(0, "Donor", Donor.Type.INDIVIDUAL, null, null, true));
      DonationService donations = new DonationService(conn, conn, conn);
      java.util.List<Donation> notified = new java.util.ArrayList<>();
      donations.addObserver((donation, donor1) -> notified.add(donation));

      PaymentService service = new PaymentService(
          conn,
          new FakePaymentGatewayAdapter(new FakePaymentProvider(0)),
          new TransactionManager(conn),
          new DonationPaymentSettlement(donations));

      PaymentOutcome outcome = service.pay(new PaymentRequest(
          "pay-1", "DONOR", donor.getId(), 5_001L, "EGP",
          new CardPaymentMethod(),
          new CardPaymentMethod().tokenize(
              new CardDetails("Test Donor", "4242 4242 4242 4242", "12/30", "123")),
          "Online donation", null));

      assertTrue(outcome.isPaid());
      assertNotNull(outcome.referenceId());
      Donation donation = donations.getDonation(outcome.referenceId());
      assertEquals(5_001L, donation.getAmountMinor());
      assertEquals(DonationType.ONLINE, donation.getType());
      assertEquals(1, notified.size());
      assertEquals(donation.getId(), notified.get(0).getId());

      Payment stored = findPaymentByKey(conn, "pay-1");
      assertEquals(PaymentStatus.PAID, stored.getStatus());
      assertEquals("DONATION", stored.getReferenceType());
      assertEquals(donation.getId(), stored.getReferenceId());
    }
  }

  @Test
  void insertsAnAlreadyPaidPaymentWithItsReference() throws Exception {
    try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:")) {
      runSchema(conn);
      Payment paid = Payment.createPending(
          "DONOR", 7L, 5_000L, "EGP", new CashPaymentMethod(), "ref-paid", null);
      paid.markPaid("DONATION", 1L);
      savePayment(conn, paid);

      Payment stored = findPaymentByKey(conn, "ref-paid");
      assertEquals(PaymentStatus.PAID, stored.getStatus());
      assertEquals("DONATION", stored.getReferenceType());
      assertEquals(1L, stored.getReferenceId());
    }
  }

  private void runSchema(Connection conn) throws Exception {
    String script;
    try (InputStream in = getClass().getResourceAsStream("/schema.sql")) {
      script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    for (String sql : script.replaceAll("(?m)--.*$", "").split(";")) {
      if (sql.isBlank()) continue;
      Statement st = conn.createStatement();
      try {
        st.execute(sql.trim());
      } finally {
        st.close();
      }
    }
  }

  private Donor saveDonor(Connection conn, Donor donor) throws SQLException {
    PreparedStatement ps = conn.prepareStatement(
        "INSERT INTO donors (name, type, email, phone, active) VALUES (?, ?, ?, ?, ?)",
        new String[]{"id"});
    ps.setString(1, donor.getName());
    ps.setString(2, donor.getType().name());
    ps.setString(3, donor.getEmail());
    ps.setString(4, donor.getPhone());
    ps.setInt(5, donor.isActive() ? 1 : 0);
    ps.executeUpdate();
    ResultSet keys = ps.getGeneratedKeys();
    if (keys.next()) {
      donor.setId(keys.getLong(1));
    }
    keys.close();
    ps.close();
    return donor;
  }

  private void savePayment(Connection conn, String reference, long donorId, long amountMinor, String status) throws SQLException {
    boolean isPaid = "PAID".equals(status);
    PreparedStatement ps = conn.prepareStatement(
        "INSERT INTO payments (payer_type, payer_id, amount_minor, currency, payment_method_id, status, idempotency_key, reference_type, reference_id, paid_at, created_at, updated_at) " +
        "VALUES ('DONOR', ?, ?, 'EGP', (SELECT id FROM payment_methods WHERE name='CASH'), ?, ?, ?, ?, ?, datetime('now'), datetime('now'))",
        new String[]{"id"});
    ps.setLong(1, donorId);
    ps.setLong(2, amountMinor);
    ps.setString(3, status);
    ps.setString(4, reference);
    if (isPaid) {
      ps.setString(5, "DONATION");
      ps.setLong(6, 1L);
      ps.setString(7, java.time.LocalDateTime.now().toString());
    } else {
      ps.setNull(5, java.sql.Types.VARCHAR);
      ps.setNull(6, java.sql.Types.BIGINT);
      ps.setNull(7, java.sql.Types.TIMESTAMP);
    }
    ps.executeUpdate();
    ps.close();
  }

  private void savePayment(Connection conn, Payment payment) throws SQLException {
    PreparedStatement ps = conn.prepareStatement(
        "INSERT INTO payments (payer_type, payer_id, amount_minor, fee_minor, currency, payment_method_id, status, idempotency_key, failure_code, failure_message, notes, reference_type, reference_id, created_at, updated_at, paid_at) " +
        "VALUES (?, ?, ?, ?, ?, (SELECT id FROM payment_methods WHERE name=?), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        new String[]{"id"});
    ps.setString(1, payment.getPayerType());
    ps.setLong(2, payment.getPayerId());
    ps.setLong(3, payment.getAmountMinor());
    ps.setLong(4, payment.getFeeMinor());
    ps.setString(5, payment.getCurrency());
    ps.setString(6, payment.getPaymentMethod().code());
    ps.setString(7, payment.getStatus().name());
    ps.setString(8, payment.getIdempotencyKey());
    ps.setString(9, payment.getFailureReason() == null ? null : payment.getFailureReason().name());
    ps.setString(10, payment.getFailureMessage());
    ps.setString(11, payment.getNotes());
    ps.setString(12, payment.getReferenceType());
    if (payment.getReferenceId() == null) {
      ps.setNull(13, java.sql.Types.BIGINT);
    } else {
      ps.setLong(13, payment.getReferenceId());
    }
    ps.setString(14, payment.getCreatedAt().toString());
    ps.setString(15, payment.getUpdatedAt().toString());
    if (payment.getPaidAt() == null) {
      ps.setNull(16, java.sql.Types.TIMESTAMP);
    } else {
      ps.setString(16, payment.getPaidAt().toString());
    }
    ps.executeUpdate();
    ps.close();
  }

  private void markPaymentPaid(Connection conn, String reference, long referenceId) throws SQLException {
    PreparedStatement ps = conn.prepareStatement(
        "UPDATE payments SET status='PAID', reference_type='DONATION', reference_id=?, paid_at=datetime('now') WHERE idempotency_key=?");
    ps.setLong(1, referenceId);
    ps.setString(2, reference);
    ps.executeUpdate();
    ps.close();
  }

  private Payment findPaymentByKey(Connection conn, String key) throws SQLException {
    PreparedStatement ps = conn.prepareStatement(
        "SELECT p.*, pm.name AS method_name FROM payments p JOIN payment_methods pm ON p.payment_method_id = pm.id WHERE p.idempotency_key=?");
    ps.setString(1, key);
    ResultSet rs = ps.executeQuery();
    Payment payment = null;
    if (rs.next()) {
      payment = mapPayment(rs);
    }
    rs.close();
    ps.close();
    return payment;
  }

  private Payment mapPayment(ResultSet rs) throws SQLException {
    Instant createdAt = Instant.parse(rs.getString("created_at"));
    Instant updatedAt = Instant.parse(rs.getString("updated_at"));
    Instant paidAt = null;
    String paidAtStr = rs.getString("paid_at");
    if (paidAtStr != null) {
      paidAt = Instant.parse(paidAtStr);
    }
    PaymentError failure = null;
    String failureCode = rs.getString("failure_code");
    if (failureCode != null) {
      failure = PaymentError.valueOf(failureCode);
    }
    long referenceIdVal = rs.getLong("reference_id");
    Long referenceId = rs.wasNull() ? null : referenceIdVal;
    return Payment.restore(
      rs.getLong("id"),
      rs.getString("payer_type"),
      rs.getLong("payer_id"),
      referenceId,
      rs.getString("reference_type"),
      rs.getLong("amount_minor"),
      rs.getLong("fee_minor"),
      rs.getString("currency"),
      rs.getString("method_name"),
      rs.getString("idempotency_key"),
      PaymentStatus.valueOf(rs.getString("status")),
      failure,
      rs.getString("failure_message"),
      rs.getString("notes"),
      createdAt,
      updatedAt,
      paidAt
    );
  }
}
