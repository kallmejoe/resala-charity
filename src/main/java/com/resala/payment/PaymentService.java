package com.resala.payment;

import com.resala.core.AuditLogManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

public class PaymentService {

  private static final Logger LOGGER = Logger.getLogger(PaymentService.class.getName());
  private static final String SELECT_WITH_METHOD =
      "SELECT p.*, pm.name AS method_name FROM payments p " +
      "JOIN payment_methods pm ON p.payment_method_id = pm.id ";

  private final Connection conn;
  private final PaymentGateway gateway;
  private final PaymentSettlement settlement;

  public PaymentService(Connection conn, PaymentGateway gateway, PaymentSettlement settlement) {
    this.conn = Objects.requireNonNull(conn, "conn is required");
    this.gateway = Objects.requireNonNull(gateway, "gateway is required");
    this.settlement = settlement;
  }

  public PaymentOutcome pay(String payerType, long payerId, PaymentCommand cmd, String notes) {
    PaymentOutcome rejection = validateInput(payerType, payerId, cmd);
    if (rejection != null) {
      return rejection;
    }

    Payment payment = Payment.createPending(
        payerType, payerId, cmd.amount(), cmd.currency(), cmd.paymentMethod(), notes);
    try {
      savePayment(payment);
    } catch (RuntimeException e) {
      LOGGER.warning("Failed to persist pending payment: " + e);
      return PaymentOutcome.rejected(
          PaymentError.PERSISTENCE_FAILURE, PaymentError.PERSISTENCE_FAILURE.message());
    }

    return charge(payment, cmd);
  }

  public List<PaymentMethod> availableMethods() {
    return gateway.getAvailableMethods();
  }

  public List<Payment> history(String payerType, long payerId) {
    if (payerType == null || payerType.isBlank()) {
      throw new IllegalArgumentException("payerType is required");
    }
    if (payerId <= 0) {
      throw new IllegalArgumentException("payerId must be positive");
    }
    return queryPayments(
        SELECT_WITH_METHOD + "WHERE p.payer_type=? AND p.payer_id=? ORDER BY p.created_at DESC, p.id DESC",
        ps -> {
          ps.setString(1, payerType);
          ps.setLong(2, payerId);
        });
  }

  public Payment get(long paymentId) {
    return findPaymentById(paymentId)
        .orElseThrow(() -> new IllegalArgumentException("Payment #" + paymentId + " not found"));
  }

  public List<Payment> listPayments() {
    return queryPayments(SELECT_WITH_METHOD + "ORDER BY p.id DESC", ps -> {});
  }

  private PaymentOutcome charge(Payment payment, PaymentCommand cmd) {
    GatewayResult result;
    try {
      result = gateway.charge(cmd);
    } catch (RuntimeException e) {
      LOGGER.warning("Unexpected gateway error for payment " + payment.getId() + ": " + e);
      payment.markFailed(PaymentError.PROVIDER_UNAVAILABLE, "Unexpected gateway error");
      savePayment(payment);
      return PaymentOutcome.failed(payment);
    }

    if (!result.approved()) {
      payment.markFailed(result.failureReason(), result.message());
      savePayment(payment);
      return PaymentOutcome.failed(payment);
    }

    if (!amountsMatch(result.amount(), payment.getAmount())
        || !payment.getCurrency().equals(result.currency())) {
      payment.markFailed(PaymentError.AMOUNT_MISMATCH, result.message());
      savePayment(payment);
      return PaymentOutcome.failed(payment);
    }

    if (settlement != null) {
      try {
        payment.markPaid("NONE", 0);
        long recordId = settlement.settle(payment);
        payment.attachReference(settlement.referenceType(), recordId);
        savePayment(payment);
        logAudit(payment, settlement.referenceType() + " #" + recordId);
        return PaymentOutcome.paid(payment);
      } catch (RuntimeException e) {
        LOGGER.warning("Settlement failed for payment " + payment.getId() + ": " + e);
        Payment failed = failPendingInStorage(
            payment,
            PaymentError.PERSISTENCE_FAILURE,
            "Approved by gateway, but settlement failed: " + e.getMessage());
        return PaymentOutcome.failed(failed);
      }
    }

    payment.markPaid("NONE", 0);
    savePayment(payment);
    logAudit(payment, null);
    return PaymentOutcome.paid(payment);
  }

  private Payment failPendingInStorage(Payment payment, PaymentError reason, String message) {
    Payment failed = Payment.restore(
        payment.getId(),
        payment.getPayerType(),
        payment.getPayerId(),
        null,
        null,
        payment.getAmount(),
        payment.getFee(),
        payment.getCurrency(),
        payment.getPaymentMethod(),
        PaymentStatus.PENDING,
        null,
        null,
        payment.getNotes(),
        payment.getCreatedAt(),
        payment.getUpdatedAt(),
        null);
    failed.markFailed(reason, message);
    savePayment(failed);
    return failed;
  }

  private PaymentOutcome validateInput(String payerType, long payerId, PaymentCommand cmd) {
    if (cmd == null) {
      return PaymentOutcome.rejected(PaymentError.INVALID_STATE, "Payment command is required.");
    }
    if (payerType == null || payerType.isBlank()) {
      return PaymentOutcome.rejected(PaymentError.INVALID_STATE, "payerType is required");
    }
    if (payerId <= 0) {
      return PaymentOutcome.rejected(PaymentError.INVALID_STATE, "payerId must be positive");
    }
    if (!Double.isFinite(cmd.amount()) || cmd.amount() <= 0) {
      return PaymentOutcome.rejected(PaymentError.INVALID_AMOUNT, PaymentError.INVALID_AMOUNT.message());
    }
    if (!"EGP".equals(cmd.currency())) {
      return PaymentOutcome.rejected(PaymentError.INVALID_CURRENCY, PaymentError.INVALID_CURRENCY.message());
    }
    if (cmd.paymentMethod() == null) {
      return PaymentOutcome.rejected(PaymentError.INVALID_STATE, "paymentMethod is required");
    }
    try {
      cmd.paymentMethod().validate(cmd);
    } catch (IllegalArgumentException e) {
      return PaymentOutcome.rejected(PaymentError.INVALID_STATE, e.getMessage());
    }
    return null;
  }

  private static boolean amountsMatch(double a, double b) {
    return Math.round(a * 100.0) == Math.round(b * 100.0);
  }

  private void logAudit(Payment payment, String settledWith) {
    String amountFormatted = String.format("%.2f %s", payment.getAmount(), payment.getCurrency());
    String feeFormatted = String.format("%.2f %s", payment.getFee(), payment.getCurrency());
    StringBuilder details = new StringBuilder();
    details.append("Payment Strategy: ").append(payment.getPaymentMethod().displayName()).append('\n');
    details.append("Command: PaymentCommand\n");
    if (settledWith != null) {
      details.append("Settled with: ").append(settledWith).append('\n');
    }
    details.append("Amount: ").append(amountFormatted).append('\n');
    details.append("Fee: ").append(feeFormatted).append('\n');
    details.append("Status: ").append(payment.getStatus());

    AuditLogManager.getInstance().log(
        "Strategy & Command",
        "Payments",
        "Payment Operations",
        payment.getPayerType() + " #" + payment.getPayerId(),
        "Payment " + payment.getPaymentMethod().displayName() + " \u2014 " + amountFormatted,
        details.toString());
  }

  private Optional<Payment> findPaymentById(long id) {
    List<Payment> matches = queryPayments(
        SELECT_WITH_METHOD + "WHERE p.id=?",
        ps -> ps.setLong(1, id));
    return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
  }

  @FunctionalInterface
  private interface StatementBinder {
    void bind(PreparedStatement ps) throws SQLException;
  }

  private List<Payment> queryPayments(String sql, StatementBinder binder) {
    List<Payment> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(sql);
      binder.bind(ps);
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapRow(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException ignored) {}
      try { if (ps != null) ps.close(); } catch (SQLException ignored) {}
    }
    return list;
  }

  private void savePayment(Payment payment) {
    if (payment.getId() == 0) {
      insertPayment(payment);
    } else {
      updatePayment(payment);
    }
  }

  private void insertPayment(Payment payment) {
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement(
          "INSERT INTO payments (payer_type, payer_id, amount, fee, currency, payment_method_id, status, " +
          "failure_code, failure_message, notes, reference_type, reference_id, created_at, updated_at, paid_at) " +
          "VALUES (?, ?, ?, ?, ?, (SELECT id FROM payment_methods WHERE name=?), ?, ?, ?, ?, ?, ?, ?, ?, ?)",
          new String[]{"id"});
      bindPaymentFields(ps, payment);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        payment.setId(keys.getLong(1));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException ignored) {}
      try { if (ps != null) ps.close(); } catch (SQLException ignored) {}
    }
  }

  private void updatePayment(Payment payment) {
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
          "UPDATE payments SET payer_type=?, payer_id=?, amount=?, fee=?, currency=?, " +
          "payment_method_id=(SELECT id FROM payment_methods WHERE name=?), status=?, failure_code=?, " +
          "failure_message=?, notes=?, reference_type=?, reference_id=?, created_at=?, updated_at=?, paid_at=? WHERE id=?");
      bindPaymentFields(ps, payment);
      ps.setLong(16, payment.getId());
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Payment not found");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException ignored) {}
    }
  }

  private void bindPaymentFields(PreparedStatement ps, Payment payment) throws SQLException {
    ps.setString(1, payment.getPayerType());
    ps.setLong(2, payment.getPayerId());
    ps.setDouble(3, payment.getAmount());
    ps.setDouble(4, payment.getFee());
    ps.setString(5, payment.getCurrency());
    ps.setString(6, payment.getPaymentMethod().code());
    ps.setString(7, payment.getStatus().name());
    ps.setString(8, payment.getFailureReason() == null ? null : payment.getFailureReason().name());
    ps.setString(9, payment.getFailureMessage());
    ps.setString(10, payment.getNotes());
    ps.setString(11, payment.getReferenceType());
    if (payment.getReferenceId() == null) {
      ps.setNull(12, java.sql.Types.BIGINT);
    } else {
      ps.setLong(12, payment.getReferenceId());
    }
    ps.setString(13, payment.getCreatedAt().toString());
    ps.setString(14, payment.getUpdatedAt().toString());
    if (payment.getPaidAt() == null) {
      ps.setNull(15, java.sql.Types.TIMESTAMP);
    } else {
      ps.setString(15, payment.getPaidAt().toString());
    }
  }

  private Payment mapRow(ResultSet rs) throws SQLException {
    Instant createdAt = Instant.parse(rs.getString("created_at"));
    Instant updatedAt = Instant.parse(rs.getString("updated_at"));
    String paidAtStr = rs.getString("paid_at");
    Instant paidAt = paidAtStr != null ? Instant.parse(paidAtStr) : null;

    String failureCode = rs.getString("failure_code");
    PaymentError failure = failureCode != null ? PaymentError.valueOf(failureCode) : null;

    long referenceIdVal = rs.getLong("reference_id");
    Long referenceId = rs.wasNull() ? null : referenceIdVal;

    PaymentMethod method = resolveMethod(rs.getString("method_name"));
    return Payment.restore(
        rs.getLong("id"),
        rs.getString("payer_type"),
        rs.getLong("payer_id"),
        referenceId,
        rs.getString("reference_type"),
        rs.getDouble("amount"),
        rs.getDouble("fee"),
        rs.getString("currency"),
        method,
        PaymentStatus.valueOf(rs.getString("status")),
        failure,
        rs.getString("failure_message"),
        rs.getString("notes"),
        createdAt,
        updatedAt,
        paidAt);
  }

  private PaymentMethod resolveMethod(String code) {
    for (PaymentMethod method : gateway.getAvailableMethods()) {
      if (method.code().equals(code)) {
        return method;
      }
    }
    throw new IllegalStateException("Unsupported stored payment method: " + code);
  }
}
