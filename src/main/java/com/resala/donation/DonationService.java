package com.resala.donation;

import com.resala.model.DonationType;
import com.resala.model.Donor;
import com.resala.notification.DonationObserver;
import com.resala.notification.DonationSubject;
import com.resala.payment.PaymentStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class DonationService implements DonationSubject {

  private final List<DonationObserver> observers = new ArrayList<>();
  private final Connection conn;
  public DonationService(Connection c1, Connection c2, Connection c3) {
    this.conn = c1;
  }

  public Donor saveDonor(Donor donor) {
    if (donor.getName() == null || donor.getName().isBlank()) {
      throw new IllegalArgumentException("Donor name is required");
    }
    if (donor.getType() == null) {
      throw new IllegalArgumentException("Donor type is required");
    }
    if (donor.getId() == 0) {
      donor.setActive(true);
      PreparedStatement ps = null;
      ResultSet keys = null;
      try {
        ps = conn.prepareStatement(
                "INSERT INTO donors (name, type, email, phone, active) VALUES (?, ?, ?, ?, ?)",
                new String[]{"id"});
        ps.setString(1, donor.getName());
        ps.setString(2, donor.getType().name());
        ps.setString(3, donor.getEmail());
        ps.setString(4, donor.getPhone());
        ps.setInt(5, donor.isActive() ? 1 : 0);
        ps.executeUpdate();
        keys = ps.getGeneratedKeys();
        if (keys.next()) {
          donor.setId(keys.getLong(1));
        }
        return donor;
      } catch (SQLException e) {
        throw new RuntimeException("Database error: " + e.getMessage(), e);
      } finally {
        try {
          if (keys != null) keys.close();
        } catch (SQLException e) {
        }
        try {
          if (ps != null) ps.close();
        } catch (SQLException e) {
        }
      }
    } else {
      PreparedStatement ps = null;
      try {
        ps = conn.prepareStatement(
                "UPDATE donors SET name=?, type=?, email=?, phone=?, active=? WHERE id=?");
        ps.setString(1, donor.getName());
        ps.setString(2, donor.getType().name());
        ps.setString(3, donor.getEmail());
        ps.setString(4, donor.getPhone());
        ps.setInt(5, donor.isActive() ? 1 : 0);
        ps.setLong(6, donor.getId());
        int updated = ps.executeUpdate();
        if (updated == 0) {
          throw new IllegalArgumentException("Donor not found");
        }
        return donor;
      } catch (SQLException e) {
        throw new RuntimeException("Database error: " + e.getMessage(), e);
      } finally {
        try {
          if (ps != null) ps.close();
        } catch (SQLException e) {
        }
      }
    }
  }


    private Donor mapDonor(ResultSet rs) throws SQLException {
      return new Donor(
              rs.getLong("id"),
              rs.getString("name"),
              Donor.Type.valueOf(rs.getString("type")),
              rs.getString("email"),
              rs.getString("phone"),
              rs.getInt("active") == 1
      );
    }

  public Donation record(DonationRequest request) {
    Donor donor = findDonorById(request.donorId());
    if (donor == null) {
      throw new IllegalArgumentException("Donor not found");
    }
    if (!donor.isActive()) {
      throw new IllegalArgumentException("Archived donors cannot make new donations");
    }
    if (request.type() == DonationType.ONLINE) {
      requireCompletedPayment(request);
    }
    checkDuplicateReference(request);
    Donation donation = new DonationFactory().create(request);
    saveDonation(donation);
    notifyObservers(donation, donor);
    return donation;
  }

  private Donor findDonorById(long id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM donors WHERE id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return mapDonor(rs);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return null;
  }

  private void checkDuplicateReference(DonationRequest request) {
    String reference = request.referenceNumber();
    if (reference == null || reference.isBlank()) {
      return;
    }
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM donations WHERE reference_number=?");
      ps.setString(1, reference);
      rs = ps.executeQuery();
      if (rs.next()) {
        throw new IllegalArgumentException(
                "Reference number " + reference + " is already used by donation #" + rs.getLong("id"));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  private void saveDonation(Donation donation) {
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO donations (donor_id, donation_type, amount_minor, item_description, quantity, estimated_value_minor, reference_number, donation_date, notes, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
              new String[]{"id"});
      ps.setLong(1, donation.getDonorId());
      ps.setString(2, donation.getType().name());
      ps.setLong(3, donation.getAmountMinor());
      ps.setString(4, donation.getItemDescription());
      if (donation.getQuantity() == null) {
        ps.setNull(5, java.sql.Types.INTEGER);
      } else {
        ps.setInt(5, donation.getQuantity());
      }
      if (donation.getEstimatedValueMinor() == null) {
        ps.setNull(6, java.sql.Types.BIGINT);
      } else {
        ps.setLong(6, donation.getEstimatedValueMinor());
      }
      ps.setString(7, donation.getReferenceNumber());
      ps.setString(8, donation.getDonationDate().toString());
      ps.setString(9, donation.getNotes());
      ps.setString(10, donation.getStatus().name());
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        donation.setId(keys.getLong(1));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public Donation recordConfirmed(DonationRequest request) {
    Donor donor = findDonorById(request.donorId());
    if (donor == null) {
      throw new IllegalArgumentException("Donor not found");
    }
    if (!donor.isActive()) {
      throw new IllegalArgumentException("Archived donors cannot make new donations");
    }
    if (request.type() != DonationType.ONLINE) {
      throw new IllegalArgumentException("recordConfirmed is only for paid online donations");
    }
    requireCompletedPayment(request);
    checkDuplicateReference(request);
    Donation donation = new DonationFactory().create(request);
    saveDonation(donation);
    return donation;
  }
  private void requireCompletedPayment(DonationRequest request) {
    String reference = request.referenceNumber();
    if (reference == null || reference.isBlank()) {
      throw new IllegalArgumentException("Online donations must be paid through the payment module");
    }
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM payments WHERE idempotency_key=?");
      ps.setString(1, reference);
      rs = ps.executeQuery();
      if (!rs.next()) {
        throw new IllegalArgumentException("No payment found for reference " + reference);
      }
      PaymentStatus status = PaymentStatus.valueOf(rs.getString("status"));
      if (status != PaymentStatus.PAID) {
        throw new IllegalArgumentException("Payment " + reference + " has not completed");
      }
      long payerId = rs.getLong("payer_id");
      if (payerId != request.donorId()) {
        throw new IllegalArgumentException("Payment " + reference + " was not made by this donor");
      }
      long amount = rs.getLong("amount_minor");
      if (request.amountMinor() == null || amount != request.amountMinor()) {
        throw new IllegalArgumentException("Payment " + reference + " does not match the donation amount");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<Donor> findActiveDonors(String query) {
    List<Donor> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      String sql = "SELECT * FROM donors WHERE active=1";
      if (query != null && !query.isBlank()) {
        sql += " AND (LOWER(name) LIKE ? OR LOWER(COALESCE(email, '')) LIKE ? OR phone LIKE ?)";
      }
      sql += " ORDER BY name";
      ps = conn.prepareStatement(sql);
      if (query != null && !query.isBlank()) {
        String like = "%" + query.trim().toLowerCase() + "%";
        ps.setString(1, like);
        ps.setString(2, like);
        ps.setString(3, like);
      }
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapDonor(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }


  public void addObserver(DonationObserver observer) {
    observers.add(observer);
  }

  public void removeObserver(DonationObserver observer) {
    observers.remove(observer);
  }

  public void notifyRecorded(Donation donation, Donor donor) {
    notifyObservers(donation, donor);
  }

  public List<Donation> findDonations(DonationFilter filter) {
    List<Donation> list = new ArrayList<>();
    StringBuilder where = new StringBuilder(" WHERE 1=1");
    List<Object> values = new ArrayList<>();
    if (filter.donorId() != null) {
      where.append(" AND donor_id=?");
      values.add(filter.donorId());
    }
    if (filter.type() != null) {
      where.append(" AND donation_type=?");
      values.add(filter.type().name());
    }
    if (filter.from() != null) {
      where.append(" AND donation_date>=?");
      values.add(java.sql.Date.valueOf(filter.from()));
    }
    if (filter.to() != null) {
      where.append(" AND donation_date<=?");
      values.add(java.sql.Date.valueOf(filter.to()));
    }
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM donations" + where + " ORDER BY donation_date DESC, id DESC");
      for (int i = 0; i < values.size(); i++) {
        ps.setObject(i + 1, values.get(i));
      }
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapDonation(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public Donation getDonation(long id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM donations WHERE id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return mapDonation(rs);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new IllegalArgumentException("Donation not found");
  }

  public Donor getDonor(long id) {
    Donor donor = findDonorById(id);
    if (donor == null) {
      throw new IllegalArgumentException("Donor not found");
    }
    return donor;
  }

  public void archiveDonor(long id) {
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE donors SET active=0 WHERE id=?");
      ps.setLong(1, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Donor not found");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public Donation updateDonation(DonationRequest request, long donationId) {
    Donation existing = getDonation(donationId);
    if (existing.getStatus() != DonationStatus.PENDING
            && existing.getStatus() != DonationStatus.COMPLETED) {
      throw new IllegalStateException(
              "Cannot edit donation #" + donationId + " in status " + existing.getStatus());
    }
    boolean amountChanged =
            request.type() == DonationType.ONLINE
                    && !Objects.equals(request.amountMinor(), existing.getAmountMinor());
    if (amountChanged) {
      requireCompletedPayment(request);
    }
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
              "UPDATE donations SET amount_minor=?, reference_number=?, donation_date=?, notes=? WHERE id=?");
      ps.setLong(1, request.amountMinor());
      ps.setString(2, request.referenceNumber());
      ps.setString(3, request.donationDate().toString());
      ps.setString(4, request.notes());
      ps.setLong(5, donationId);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Donation not found");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return getDonation(donationId);
  }

  public void deleteDonation(long id) {
    Donation donation = getDonation(id);
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM payments WHERE reference_type='DONATION' AND reference_id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        throw new IllegalStateException(
                "Cannot delete donation #" + id + ": payment #" + rs.getLong("id") + " references it");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM donations WHERE id=?");
      ps.setLong(1, id);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Donation not found");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public String yearlyStatement(long donorId, int year) {
    Donor donor = getDonor(donorId);
    if (year < 2000 || year > java.time.Year.now().getValue()) {
      throw new IllegalArgumentException("Enter a valid year");
    }
    long total = monetaryTotalForDonorYear(donorId, year);
    return (
            "RESALA CHARITY\nYearly statement\nDonor: " +
                    donor.getName() +
                    "\nYear: " +
                    year +
                    "\nMonetary donations: " +
                    BasicReceipt.money(total)
    );
  }

  private long monetaryTotalForDonorYear(long donorId, int year) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT COALESCE(SUM(amount_minor), 0) FROM donations WHERE donor_id=? AND donation_type IN ('ONLINE', 'CHECK') AND strftime('%Y', donation_date)=?");
      ps.setLong(1, donorId);
      ps.setString(2, String.valueOf(year));
      rs = ps.executeQuery();
      if (rs.next()) {
        return rs.getLong(1);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return 0;
  }

  public String receipt(long donationId) {
    Donation donation = getDonation(donationId);
    Donor donor = getDonor(donation.getDonorId());
    Receipt receipt = new ThankYouReceiptDecorator(new BasicReceipt(donation, donor));
    if (donation.getType() != DonationType.IN_KIND) {
      receipt = new TaxReceiptDecorator(receipt);
    }
    return receipt.render();
  }

  private Donation mapDonation(ResultSet rs) throws SQLException {
    DonationType type = DonationType.valueOf(rs.getString("donation_type"));
    Integer quantity = rs.wasNull() ? null : rs.getInt("quantity");
    Long estimated = rs.wasNull() ? null : rs.getLong("estimated_value_minor");
    DonationRequest request = new DonationRequest(
            rs.getLong("donor_id"),
            type,
            rs.getLong("amount_minor"),
            rs.getString("item_description"),
            quantity,
            estimated,
            rs.getString("reference_number"),
            LocalDate.parse(rs.getString("donation_date")),
            rs.getString("notes")
    );
    Donation donation = new DonationFactory().create(request);
    donation.setId(rs.getLong("id"));
    donation.setStatus(DonationStatus.valueOf(rs.getString("status")));
    return donation;
  }

  private void notifyObservers(Donation donation, Donor donor) {
    for (DonationObserver observer : observers) observer.onDonationRecorded(donation, donor);
  }
}
