package com.resala.donation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.resala.model.DonationType;
import com.resala.model.Donor;
import com.resala.payment.CashPaymentMethod;
import com.resala.payment.Payment;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DonationServicePaymentTest {

  private static final long DONOR_ID = 7L;
  private static final long AMOUNT_MINOR = 25_000L;
  private static final double AMOUNT = 250.0;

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
  void rejectsDirectRecordCallForOnlineDonations() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);

    assertThrows(IllegalArgumentException.class,
        () -> service.record(online("PAY-1", DONOR_ID, AMOUNT_MINOR)));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentIsNull() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);

    assertThrows(IllegalArgumentException.class,
        () -> service.recordConfirmed(online("PAY-1", DONOR_ID, AMOUNT_MINOR), null));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentIsNotPaid() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    Payment pending = Payment.createPending(
        "DONOR", DONOR_ID, AMOUNT, "EGP", new CashPaymentMethod(), null);
    pending.setId(1L);

    assertThrows(IllegalArgumentException.class,
        () -> service.recordConfirmed(online("PAY-1", DONOR_ID, AMOUNT_MINOR), pending));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentBelongsToAnotherDonor() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    Payment paid = paidPayment(DONOR_ID + 1, AMOUNT);

    assertThrows(IllegalArgumentException.class,
        () -> service.recordConfirmed(online("PAY-1", DONOR_ID, AMOUNT_MINOR), paid));
    assertEquals(0, countDonations());
  }

  @Test
  void rejectsOnlineDonationWhenPaymentAmountDiffers() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    Payment paid = paidPayment(DONOR_ID, AMOUNT + 0.01);

    assertThrows(IllegalArgumentException.class,
        () -> service.recordConfirmed(online("PAY-1", DONOR_ID, AMOUNT_MINOR), paid));
    assertEquals(0, countDonations());
  }

  @Test
  void recordsAndNotifiesOnlineDonationOnlyForMatchingCompletedPayment() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    List<Donation> notified = new ArrayList<>();
    service.addObserver((donation, donor) -> notified.add(donation));
    Payment paid = paidPayment(DONOR_ID, AMOUNT);

    Donation donation = service.recordConfirmed(online("PAY-1", DONOR_ID, AMOUNT_MINOR), paid);

    assertEquals(1, countDonations());
    assertEquals(donation.getId(), getDonationById(donation.getId()).getId());
    assertEquals(1, notified.size());
    assertEquals(donation.getId(), notified.get(0).getId());
  }

  @Test
  void checkDonationsDoNotRequireAPayment() throws Exception {
    saveDonor(DONOR_ID, "Donor", Donor.Type.INDIVIDUAL, true);
    DonationRequest request = new DonationRequest(
        DONOR_ID, DonationType.CHECK, AMOUNT_MINOR, null, null, null,
        "check-123", LocalDate.now(), null);

    Donation donation = service.record(request);

    assertEquals(1, countDonations());
    assertEquals(donation.getId(), getDonationById(donation.getId()).getId());
  }

  private Payment paidPayment(long donorId, double amount) {
    Payment payment = Payment.createPending(
        "DONOR", donorId, amount, "EGP", new CashPaymentMethod(), null);
    payment.setId(1L);
    payment.markPaid("NONE", 0L);
    return payment;
  }

  private void saveDonor(long id, String name, Donor.Type type, boolean active) throws SQLException {
    try (PreparedStatement ps = conn.prepareStatement(
        "INSERT INTO donors (id, name, type, email, phone, active) VALUES (?, ?, ?, ?, ?, ?)")) {
      ps.setLong(1, id);
      ps.setString(2, name);
      ps.setString(3, type.name());
      ps.setString(4, null);
      ps.setString(5, null);
      ps.setInt(6, active ? 1 : 0);
      ps.executeUpdate();
    }
  }

  private DonationRequest online(String reference, long donorId, long amountMinor) {
    return new DonationRequest(
        donorId, DonationType.ONLINE, amountMinor, null, null, null,
        reference, LocalDate.now(), null);
  }

  private int countDonations() throws SQLException {
    try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM donations");
         ResultSet rs = ps.executeQuery()) {
      rs.next();
      return rs.getInt(1);
    }
  }

  private Donation getDonationById(long id) throws SQLException {
    try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM donations WHERE id=?")) {
      ps.setLong(1, id);
      try (ResultSet rs = ps.executeQuery()) {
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
              rs.getString("notes")));
          donation.setId(rs.getLong("id"));
          donation.setStatus(DonationStatus.valueOf(rs.getString("status")));
        }
        return donation;
      }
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
}
