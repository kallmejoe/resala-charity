package com.resala.donation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.resala.core.DatabaseManager;
import com.resala.model.DonationType;
import com.resala.model.Donor;
import com.resala.payment.CashPaymentMethod;
import com.resala.payment.Payment;
import com.resala.payment.PaymentStatus;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DonationServicePaymentTest {

  private static final long DONOR_ID = 7L;
  private static final long AMOUNT = 25_000L;

  private Connection conn;
  private DonationService service;

  @BeforeEach
  void setUp() throws Exception {
    conn = DriverManager.getConnection("jdbc:sqlite::memory:");
    runSchema(conn);
    service = new DonationService(conn, conn, conn);
  }

  @AfterEach
  void tearDown() throws Exception {
    if (conn != null && !conn.isClosed()) {
      conn.close();
    }
  }

  @Test
  void rejectsOnlineDonationWhenReferenceHasNoPayment() throws Exception {
    assertThrows(IllegalArgumentException.class,
        () -> service.record(online("unknown-ref", DONOR_ID, AMOUNT)));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentIsNotPaid() throws Exception {
    savePayment("ref-1", DONOR_ID, AMOUNT, PaymentStatus.PENDING.name());

    assertThrows(IllegalArgumentException.class,
        () -> service.record(online("ref-1", DONOR_ID, AMOUNT)));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentBelongsToAnotherDonor() throws Exception {
    savePayment("ref-1", DONOR_ID + 1, AMOUNT, PaymentStatus.PAID.name());

    assertThrows(IllegalArgumentException.class,
        () -> service.record(online("ref-1", DONOR_ID, AMOUNT)));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentAmountDiffers() throws Exception {
    savePayment("ref-1", DONOR_ID, AMOUNT + 1, PaymentStatus.PAID.name());

    assertThrows(IllegalArgumentException.class,
        () -> service.record(online("ref-1", DONOR_ID, AMOUNT)));
    assertEquals(0, countDonations());
  }

  @Test
  void recordsAndNotifiesOnlineDonationOnlyForMatchingCompletedPayment() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    savePayment("ref-1", DONOR_ID, AMOUNT, PaymentStatus.PAID.name());

    Donation donation = service.record(online("ref-1", DONOR_ID, AMOUNT));

    assertEquals(1, countDonations());
    assertEquals(donation.getId(), getDonationById(donation.getId()).getId());
  }

  @Test
  void recordConfirmedAppliesTheSamePaymentChecks() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    savePayment("ref-1", DONOR_ID, AMOUNT, PaymentStatus.PAID.name());

    Donation donation = service.recordConfirmed(online("ref-1", DONOR_ID, AMOUNT));

    assertEquals(1, countDonations());
    assertEquals(donation.getId(), getDonationById(donation.getId()).getId());
  }

  @Test
  void recordConfirmedRejectsUnpaidReference() throws Exception {
    assertThrows(IllegalArgumentException.class,
        () -> service.recordConfirmed(online("unknown-ref", DONOR_ID, AMOUNT)));
    assertEquals(0, countDonations());
  }

  @Test
  void checkDonationsDoNotRequireAPayment() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    DonationRequest request = new DonationRequest(
        DONOR_ID, DonationType.CHECK, AMOUNT, null, null, null,
        "check-123", LocalDate.now(), null);

    Donation donation = service.record(request);

    assertEquals(1, countDonations());
    assertEquals(donation.getId(), getDonationById(donation.getId()).getId());
  }

  private void saveDonor(long id, String name, Donor.Type type, boolean active) throws SQLException {
    PreparedStatement ps = conn.prepareStatement(
        "INSERT INTO donors (id, name, type, email, phone, active) VALUES (?, ?, ?, ?, ?, ?)");
    ps.setLong(1, id);
    ps.setString(2, name);
    ps.setString(3, type.name());
    ps.setString(4, null);
    ps.setString(5, null);
    ps.setInt(6, active ? 1 : 0);
    ps.executeUpdate();
    ps.close();
  }

  private DonationRequest online(String reference, long donorId, long amountMinor) {
    return new DonationRequest(
        donorId, DonationType.ONLINE, amountMinor, null, null, null,
        reference, LocalDate.now(), null);
  }

  private void savePayment(String reference, long donorId, long amountMinor, String status) throws SQLException {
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

  private int countDonations() throws SQLException {
    PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM donations");
    ResultSet rs = ps.executeQuery();
    rs.next();
    int count = rs.getInt(1);
    rs.close();
    ps.close();
    return count;
  }

  private Donation getDonationById(long id) throws SQLException {
    PreparedStatement ps = conn.prepareStatement("SELECT * FROM donations WHERE id=?");
    ps.setLong(1, id);
    ResultSet rs = ps.executeQuery();
    Donation donation = null;
    if (rs.next()) {
      donation = new DonationFactory().create(new DonationRequest(
          rs.getLong("donor_id"),
          DonationType.valueOf(rs.getString("donation_type")),
          rs.getLong("amount_minor"),
          rs.getString("item_description"),
          rs.wasNull() ? null : rs.getInt("quantity"),
          rs.wasNull() ? null : rs.getLong("estimated_value_minor"),
          rs.getString("reference_number"),
          LocalDate.parse(rs.getString("donation_date")),
          rs.getString("notes")
      ));
      donation.setId(rs.getLong("id"));
      donation.setStatus(DonationStatus.valueOf(rs.getString("status")));
    }
    rs.close();
    ps.close();
    return donation;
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
}
