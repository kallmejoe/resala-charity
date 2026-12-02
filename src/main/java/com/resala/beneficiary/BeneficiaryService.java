package com.resala.beneficiary;

import com.resala.beneficiary.policy.ByNeedDistributionPolicy;
import com.resala.beneficiary.policy.DistributionPolicy;
import com.resala.model.Beneficiary;
import com.resala.model.NeedType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class BeneficiaryService {

  private Connection conn;
  private DistributionPolicy distributionPolicy;

  public BeneficiaryService(Connection c) {

    this(c, new ByNeedDistributionPolicy());
  }

  public BeneficiaryService(Connection c, DistributionPolicy distributionPolicy) {
    this.conn = c;
    this.distributionPolicy = Objects.requireNonNull(distributionPolicy, "Distribution policy must not be null");
  }

  public void setDistributionPolicy(DistributionPolicy distributionPolicy) {

    this.distributionPolicy = Objects.requireNonNull(distributionPolicy, "Distribution policy must not be null");
  }

  public DistributionPolicy getDistributionPolicy() {
    return distributionPolicy;
  }

  public Beneficiary add(Beneficiary b) {
    validate(b);
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO beneficiaries (name, phone, household_size, need_type_id, status, notes, impact_score) VALUES (?, ?, ?, ?, ?, ?, ?)",
              new String[]{"id"});
      ps.setString(1, b.getName());
      ps.setString(2, b.getPhone());
      ps.setInt(3, b.getHouseholdSize());
      ps.setInt(4, b.getNeedTypeId());
      ps.setString(5, b.getStatus().name());
      ps.setString(6, b.getNotes());
      ps.setInt(7, b.getImpactScore());
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        b.setId(keys.getLong(1));
      }
      return b;
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public Beneficiary update(Beneficiary b) {
    if (b.getId() <= 0) {
      throw new IllegalArgumentException("Invalid beneficiary ID");
    }
    getBeneficiary(b.getId());
    validate(b);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
              "UPDATE beneficiaries SET name=?, phone=?, household_size=?, need_type_id=?, status=?, notes=?, impact_score=? WHERE id=?");
      ps.setString(1, b.getName());
      ps.setString(2, b.getPhone());
      ps.setInt(3, b.getHouseholdSize());
      ps.setInt(4, b.getNeedTypeId());
      ps.setString(5, b.getStatus().name());
      ps.setString(6, b.getNotes());
      ps.setInt(7, b.getImpactScore());
      ps.setLong(8, b.getId());
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Beneficiary not found: #" + b.getId());
      }
      return b;
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<Beneficiary> findAll() {
    List<Beneficiary> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM beneficiaries ORDER BY name");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapBeneficiary(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;

  }

  public Beneficiary findById(long id) {

    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM beneficiaries WHERE id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return mapBeneficiary(rs);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return null;
  }

  public Beneficiary getBeneficiary(long id) {
    Beneficiary b = findById(id);
    if (b == null) {
      throw new IllegalArgumentException("Beneficiary not found: #" + id);
    }
    return b;
  }

  public void delete(long id) {
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM beneficiaries WHERE id=?");
      ps.setLong(1, id);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Beneficiary not found: #" + id);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public void setImpactScore(long beneficiaryId, int score) {
    if (score < 0 || score > 10) {
      throw new IllegalArgumentException("Impact score must be between 0 and 10.");
    }
    Beneficiary b = getBeneficiary(beneficiaryId);
    b.setImpactScore(score);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE beneficiaries SET impact_score=? WHERE id=?");
      ps.setInt(1, score);
      ps.setLong(2, beneficiaryId);
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public List<NeedType> listNeedTypes() {
    List<NeedType> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM need_types ORDER BY id");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(new NeedType(rs.getInt("id"), rs.getString("name")));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public NeedType getNeedType(int id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM need_types WHERE id=?");
      ps.setInt(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return new NeedType(rs.getInt("id"), rs.getString("name"));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new IllegalArgumentException("Need type not found: #" + id);
  }

  public NeedType addNeedType(String name) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Need type name is required.");
    }
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement("INSERT INTO need_types (name) VALUES (?)", new String[]{"id"});
      ps.setString(1, name.trim());
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        return new NeedType(keys.getInt(1), name.trim());
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new RuntimeException("No generated keys returned");
  }

  public NeedType updateNeedType(int id, String name) {
    if (id <= 0) {
      throw new IllegalArgumentException("Invalid need type ID: " + id);
    }
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Need type name is required.");
    }
    getNeedType(id);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE need_types SET name=? WHERE id=?");
      ps.setString(1, name.trim());
      ps.setInt(2, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Need type not found: #" + id);
      }
      return getNeedType(id);
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public void deleteNeedType(int id) {
    getNeedType(id);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM need_types WHERE id=?");
      ps.setInt(1, id);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Need type not found: #" + id);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  public Distribution recordDistribution(
          long beneficiaryId,
          Long donationId,
          String itemDescription,
          int quantity,
          LocalDate distributionDate,
          String notes
  ) {
    Beneficiary b = getBeneficiary(beneficiaryId);
    if (b.getStatus() == Beneficiary.Status.CLOSED) {
      throw new IllegalStateException("Cannot distribute to a CLOSED beneficiary (" + b.getName() + ").");
    }
    if (itemDescription == null || itemDescription.isBlank()) {
      throw new IllegalArgumentException("Item description is required.");
    }
    if (quantity <= 0) {
      throw new IllegalArgumentException("Quantity must be greater than 0.");
    }
    if (distributionDate == null) {
      distributionDate = LocalDate.now();
    }

    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
              "INSERT INTO distributions (beneficiary_id, donation_id, item_description, quantity, distribution_date, notes) VALUES (?, ?, ?, ?, ?, ?)",
              new String[]{"id"});
      ps.setLong(1, beneficiaryId);
      if (donationId == null) {
        ps.setNull(2, java.sql.Types.BIGINT);
      } else {
        ps.setLong(2, donationId);
      }
      ps.setString(3, itemDescription.trim());
      ps.setInt(4, quantity);
      ps.setString(5, distributionDate.toString());
      ps.setString(6, notes);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        long id = keys.getLong(1);
        return new Distribution(id, beneficiaryId, donationId, itemDescription.trim(), quantity, distributionDate, notes);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new RuntimeException("No generated keys returned");
  }

  public List<Distribution> getDistributionHistory(long beneficiaryId) {
    getBeneficiary(beneficiaryId);
    List<Distribution> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM distributions WHERE beneficiary_id=? ORDER BY distribution_date DESC, id DESC");
      ps.setLong(1, beneficiaryId);
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapDistribution(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public Map<Beneficiary, Integer> previewDistribution(int totalItems) {
    if (totalItems <= 0) {
      throw new IllegalArgumentException("Total items must be greater than 0.");
    }
    List<Beneficiary> activeBeneficiaries = new ArrayList<>();
    List<Beneficiary> all = findAll();
    for (Beneficiary b : all) {
      if (b.getStatus() == Beneficiary.Status.ACTIVE) {
        activeBeneficiaries.add(b);
      }
    }
    return distributionPolicy.allocate(activeBeneficiaries, totalItems);
  }

  public List<Distribution> distributeByPolicy(
          String itemDescription,
          int totalItems,
          Long donationId,
          LocalDate distributionDate,
          String notes
  ) {
    if (itemDescription == null || itemDescription.isBlank()) {
      throw new IllegalArgumentException("Item description is required.");
    }
    if (totalItems <= 0) {
      throw new IllegalArgumentException("Total items must be greater than 0.");
    }
    if (distributionDate == null) {
      distributionDate = LocalDate.now();
    }

    Map<Beneficiary, Integer> allocation = previewDistribution(totalItems);
    List<Distribution> recorded = new ArrayList<>();

    String policyNote = (notes != null && !notes.isBlank())
            ? notes.trim() + " (" + distributionPolicy.getName() + ")"
            : "Allocated via " + distributionPolicy.getName();

    for (Map.Entry<Beneficiary, Integer> entry : allocation.entrySet()) {
      int qty = entry.getValue();
      if (qty > 0) {
        Distribution d = recordDistribution(
                entry.getKey().getId(),
                donationId,
                itemDescription.trim(),
                qty,
                distributionDate,
                policyNote
        );
        recorded.add(d);
      }
    }
    return recorded;
  }

  private void validate(Beneficiary b) {
    if (b.getName() == null || b.getName().isBlank()) {
      throw new IllegalArgumentException("Beneficiary name is required.");
    }
    if (b.getHouseholdSize() <= 0) {
      throw new IllegalArgumentException("Household size must be at least 1.");
    }
    if (b.getStatus() == null) {
      b.setStatus(Beneficiary.Status.ACTIVE);
    }
  }
  private Beneficiary mapBeneficiary(ResultSet rs) throws SQLException {
    return new Beneficiary(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("phone"),
            rs.getInt("household_size"),
            rs.getInt("need_type_id"),
            Beneficiary.Status.valueOf(rs.getString("status")),
            rs.getString("notes"),
            rs.getInt("impact_score")
    );
  }

  private Distribution mapDistribution(ResultSet rs) throws SQLException {
    long id = rs.getLong("id");
    long beneficiaryId = rs.getLong("beneficiary_id");
    long donationIdVal = rs.getLong("donation_id");
    Long donationId = rs.wasNull() ? null : donationIdVal;
    String itemDescription = rs.getString("item_description");
    int quantity = rs.getInt("quantity");
    LocalDate distributionDate = LocalDate.parse(rs.getString("distribution_date"));
    String notes = rs.getString("notes");
    return new Distribution(id, beneficiaryId, donationId, itemDescription, quantity, distributionDate, notes);
  }
}
