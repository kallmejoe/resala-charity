package com.resala.payment;

import com.resala.core.AuditLogManager;
import com.resala.core.TransactionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

public class PaymentService {

  private static final Logger LOGGER = Logger.getLogger(PaymentService.class.getName());

  private final Connection conn;
  private final PaymentGateway gateway;
  private final TransactionManager tx;
  private final PaymentSettlement settlement;

  public PaymentService(Connection conn, PaymentGateway gateway,
                        TransactionManager tx, PaymentSettlement settlement) {
    this.conn = conn;
    this.gateway = gateway;
    this.tx = tx;
    this.settlement = settlement;
  }

  public PaymentOutcome pay(PaymentRequest request) {
    try {
      validate(request);
    } catch (PaymentException e) {
      return PaymentOutcome.rejected(e);
    } catch (IllegalArgumentException e) {
      return PaymentOutcome.rejected(new PaymentException(PaymentError.INVALID_STATE, null, e.getMessage(), e));
    }

    Optional<Payment> existing = findPaymentByIdempotencyKey(request.idempotencyKey());
    if (existing.isPresent()) {
      return resumeOrReturn(existing.get(), request);
    }

    Payment payment = Payment.createPending(request.payerType(), request.payerId(), request.amountMinor(),
            request.currency(), request.paymentMethod(), request.idempotencyKey(), request.notes());
    try {
      savePayment(payment);
    } catch (RuntimeException e) {
      Optional<Payment> raced = findPaymentByIdempotencyKey(request.idempotencyKey());
      if (raced.isPresent()) return resumeOrReturn(raced.get(), request);
      return PaymentOutcome.rejected(new PaymentException(PaymentError.PERSISTENCE_FAILURE, null,
              "Payment could not be recorded. Try again.", e));
    }

    return charge(payment, request.paymentToken(), request.description());
  }

  private PaymentOutcome charge(Payment payment, String token, String description) {
    GatewayResult result;
    try {
      result = gateway.charge(new PaymentCommand(
              payment.getIdempotencyKey(), payment.getAmountMinor(), payment.getCurrency(),
              payment.getPaymentMethod(), token, description));
    } catch (RuntimeException e) {
      LOGGER.warning("Unexpected gateway error for payment " + payment.getId() + ": " + e);
      return PaymentOutcome.pending(payment, PaymentError.PROVIDER_UNAVAILABLE, "Unexpected gateway error");
    }

    if (!result.approved()) {
      PaymentError reason = result.failureReason();
      if (isAmbiguous(reason)) {
        return PaymentOutcome.pending(payment, reason, result.message());
      }
      payment.markFailed(reason, result.message());
      savePayment(payment);
      return PaymentOutcome.failed(payment);
    }
    if (result.amountMinor() != payment.getAmountMinor()
            || !result.currency().equals(payment.getCurrency())) {
      payment.markFailed(PaymentError.AMOUNT_MISMATCH, result.message());
      savePayment(payment);
      return PaymentOutcome.failed(payment);
    }

    if (settlement != null) {
      long recordId;
      try {
        recordId = tx.inTransaction(() -> {
          payment.markPaid("NONE", 0);
          savePayment(payment);
          long settledId = settlement.settle(payment);
          payment.attachReference(settlement.referenceType(), settledId);
          savePayment(payment);
          return settledId;
        });
      } catch (RuntimeException e) {
        LOGGER.warning("Settlement failed for payment " + payment.getId() + ": " + e);
        return PaymentOutcome.pending(payment, PaymentError.PERSISTENCE_FAILURE, "approved but not recorded");
      }
      try {
        settlement.afterCommit(payment, recordId);
      } catch (RuntimeException e) {
        LOGGER.warning("afterCommit failed for payment " + payment.getId() + ": " + e);
      }
      AuditLogManager.getInstance().log(
              "Strategy & Command",
              "Payments",
              "Payment Operations",
              payment.getPayerType() + " #" + payment.getPayerId(),
              "Payment " + payment.getPaymentMethod().displayName() + " — " + (payment.getAmountMinor() / 100.0) + " " + payment.getCurrency(),
              "Payment Strategy: " + payment.getPaymentMethod().displayName() + "\n"
                      + "Command: PaymentCommand\n"
                      + "Settled with: " + settlement.referenceType() + " #" + recordId + "\n"
                      + "Amount: " + (payment.getAmountMinor() / 100.0) + " " + payment.getCurrency() + "\n"
                      + "Fee: " + (payment.getFeeMinor() / 100.0) + " " + payment.getCurrency() + "\n"
                      + "Idempotency Key: " + payment.getIdempotencyKey() + "\n"
                      + "Status: " + payment.getStatus()
      );
      return PaymentOutcome.paid(payment);
    }

    payment.markPaid("NONE", 0);
    savePayment(payment);
    AuditLogManager.getInstance().log(
            "Strategy & Command",
            "Payments",
            "Payment Operations",
            payment.getPayerType() + " #" + payment.getPayerId(),
            "Payment " + payment.getPaymentMethod().displayName() + " — " + (payment.getAmountMinor() / 100.0) + " " + payment.getCurrency(),
            "Payment Strategy: " + payment.getPaymentMethod().displayName() + "\n"
                    + "Command: PaymentCommand\n"
                    + "Amount: " + (payment.getAmountMinor() / 100.0) + " " + payment.getCurrency() + "\n"
                    + "Fee: " + (payment.getFeeMinor() / 100.0) + " " + payment.getCurrency() + "\n"
                    + "Idempotency Key: " + payment.getIdempotencyKey() + "\n"
                    + "Status: " + payment.getStatus()
    );
    return PaymentOutcome.paid(payment);
  }

  public List<PaymentMethod> availableMethods() {
    return gateway.getAvailableMethods();
  }

  public Payment get(long paymentId) {
    return findPaymentById(paymentId)
            .orElseThrow(() -> new PaymentException(PaymentError.INVALID_STATE, paymentId, "not found", null));
  }

  public List<Payment> listPayments() {
    List<Payment> list = new java.util.ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT p.*, pm.name AS method_name FROM payments p JOIN payment_methods pm ON p.payment_method_id = pm.id ORDER BY p.id DESC");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(mapPayment(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  private PaymentOutcome resumeOrReturn(Payment existing, PaymentRequest request) {
    if (!matches(existing, request)) {
      return PaymentOutcome.rejected(new PaymentException(PaymentError.IDEMPOTENCY_CONFLICT, existing.getId(),
              "idempotency key was already used with different payment details", null));
    }
    if (existing.getStatus() == PaymentStatus.PAID) {
      return PaymentOutcome.paid(existing);
    }
    if (existing.getStatus() == PaymentStatus.FAILED) {
      return PaymentOutcome.failed(existing);
    }
    return charge(existing, request.paymentToken(), request.description());
  }

  private boolean matches(Payment payment, PaymentRequest request) {
    return payment.getPayerType().equals(request.payerType())
            && payment.getPayerId() == request.payerId()
            && payment.getAmountMinor() == request.amountMinor()
            && payment.getCurrency().equals(request.currency())
            && payment.getPaymentMethodCode().equals(request.paymentMethod().code());
  }

  private boolean isAmbiguous(PaymentError reason) {
    return reason == PaymentError.PROVIDER_TIMEOUT
            || reason == PaymentError.PROVIDER_UNAVAILABLE;
  }

  private void validate(PaymentRequest request) {
    if (request == null) throw new IllegalArgumentException("request is required");
    if (request.idempotencyKey() == null || request.idempotencyKey().isBlank()) {
      throw new IllegalArgumentException("idempotencyKey is required");
    }
    if (request.payerType() == null || request.payerType().isBlank()) {
      throw new IllegalArgumentException("payerType is required");
    }
    if (request.payerId() <= 0) throw new IllegalArgumentException("payerId must be positive");
    if (request.amountMinor() <= 0) throw new PaymentException(PaymentError.INVALID_AMOUNT, null,
            "amount=" + request.amountMinor(), null);
    if (!"EGP".equals(request.currency())) throw new PaymentException(PaymentError.INVALID_CURRENCY, null,
            "currency=" + request.currency(), null);
    if (request.paymentMethod() == null) throw new IllegalArgumentException("paymentMethod is required");
    request.paymentMethod().validate(new PaymentCommand(
            request.idempotencyKey(), request.amountMinor(), request.currency(),
            request.paymentMethod(), request.paymentToken(), request.description()));
  }

  private Optional<Payment> findPaymentByIdempotencyKey(String key) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT p.*, pm.name AS method_name FROM payments p JOIN payment_methods pm ON p.payment_method_id = pm.id WHERE p.idempotency_key=?");
      ps.setString(1, key);
      rs = ps.executeQuery();
      if (rs.next()) {
        return Optional.of(mapPayment(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return Optional.empty();
  }

  private Optional<Payment> findPaymentById(long id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement(
              "SELECT p.*, pm.name AS method_name FROM payments p JOIN payment_methods pm ON p.payment_method_id = pm.id WHERE p.id=?");
      ps.setLong(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return Optional.of(mapPayment(rs));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return Optional.empty();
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
              "INSERT INTO payments (payer_type, payer_id, amount_minor, fee_minor, currency, payment_method_id, status, idempotency_key, failure_code, failure_message, notes, reference_type, reference_id, created_at, updated_at, paid_at) VALUES (?, ?, ?, ?, ?, (SELECT id FROM payment_methods WHERE name=?), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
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
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        payment.setId(keys.getLong(1));
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  private void updatePayment(Payment payment) {
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement(
              "UPDATE payments SET payer_type=?, payer_id=?, amount_minor=?, fee_minor=?, currency=?, payment_method_id=(SELECT id FROM payment_methods WHERE name=?), status=?, idempotency_key=?, failure_code=?, failure_message=?, notes=?, reference_type=?, reference_id=?, created_at=?, updated_at=?, paid_at=? WHERE id=?");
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
      ps.setLong(17, payment.getId());
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Payment not found");
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  private Payment mapPayment(ResultSet rs) throws SQLException {
    java.time.Instant createdAt = java.time.Instant.parse(rs.getString("created_at"));
    java.time.Instant updatedAt = java.time.Instant.parse(rs.getString("updated_at"));
    java.time.Instant paidAt = null;
    String paidAtStr = rs.getString("paid_at");
    if (paidAtStr != null) {
      paidAt = java.time.Instant.parse(paidAtStr);
    }
    com.resala.payment.PaymentError failure = null;
    String failureCode = rs.getString("failure_code");
    if (failureCode != null) {
      failure = com.resala.payment.PaymentError.valueOf(failureCode);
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
            com.resala.payment.PaymentStatus.valueOf(rs.getString("status")),
            failure,
            rs.getString("failure_message"),
            rs.getString("notes"),
            createdAt,
            updatedAt,
            paidAt
    );
  }
}