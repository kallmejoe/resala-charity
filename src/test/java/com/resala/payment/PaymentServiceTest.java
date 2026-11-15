package com.resala.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.resala.core.TransactionManager;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {

  private Connection conn;
  private StubGateway gateway = new StubGateway();
  private PaymentService service;

  @BeforeEach
  void setUp() throws Exception {
    conn = DriverManager.getConnection("jdbc:sqlite::memory:");
    runSchema(conn);
    gateway = new StubGateway();
    service = new PaymentService(conn, gateway, new TransactionManager(conn), null);
  }

  @AfterEach
  void tearDown() throws Exception {
    if (conn != null && !conn.isClosed()) {
      conn.close();
    }
  }

  @Test
  void retryableProviderFailureLeavesPaymentPending() throws Exception {
    gateway.result = GatewayResult.failed(PaymentError.PROVIDER_TIMEOUT, "timeout", 5_000L, "EGP");

    PaymentOutcome outcome = service.pay(request("key-1", 5_000L));

    assertEquals(PaymentStatus.PENDING, outcome.status());
    assertTrue(outcome.canRetry());
    assertEquals(PaymentStatus.PENDING, findPaymentByKey("key-1").getStatus());
  }

  @Test
  void definitiveDeclineMarksPaymentFailed() throws Exception {
    gateway.result = GatewayResult.failed(PaymentError.PROVIDER_DECLINED, "declined", 5_000L, "EGP");

    PaymentOutcome outcome = service.pay(request("key-1", 5_000L));

    assertEquals(PaymentStatus.FAILED, outcome.status());
    assertEquals(PaymentStatus.FAILED, findPaymentByKey("key-1").getStatus());
  }

  @Test
  void reusingAKeyWithDifferentDetailsIsRejected() throws Exception {
    gateway.result = GatewayResult.approved(5_000L, "EGP", "ok");
    service.pay(request("key-1", 5_000L));

    PaymentOutcome outcome = service.pay(request("key-1", 6_000L));

    assertEquals(PaymentError.IDEMPOTENCY_CONFLICT, outcome.error());
  }

  @Test
  void cardPaymentWithoutATokenIsRejectedBeforeTheGateway() throws Exception {
    PaymentOutcome outcome = service.pay(new PaymentRequest(
        "key-1", "DONOR", 7L, 5_000L, "EGP", new CardPaymentMethod(), null, "test", null));

    assertEquals(PaymentError.INVALID_STATE, outcome.error());
    assertEquals(0, gateway.calls);
  }

  @Test
  void forwardsTheCardTokenToTheGateway() throws Exception {
    gateway.result = GatewayResult.approved(5_000L, "EGP", "ok");
    String token = new CardPaymentMethod().tokenize(
        new CardDetails("Test User", "4242 4242 4242 4242", "12/30", "123"));

    service.pay(new PaymentRequest("key-1", "DONOR", 7L, 5_000L, "EGP",
        new CardPaymentMethod(), token, "test", null));

    assertEquals(token, gateway.lastCommand.token());
  }

  @Test
  void pendingPaymentIsRetriedDirectlyInsteadOfRecursing() throws Exception {
    Payment pending = Payment.createPending(
        "DONOR", 7L, 5_000L, "EGP", new CashPaymentMethod(), "key-1", null);
    pending.setId(1L);
    savePayment(pending);
    gateway.result = GatewayResult.approved(5_000L, "EGP", "ok");

    PaymentOutcome outcome = service.pay(request("key-1", 5_000L));

    assertEquals(PaymentStatus.PAID, outcome.status());
    assertEquals(1, gateway.calls);
  }

  @Test
  void settlementSeesPaidPaymentAndReferenceIsAttached() throws Exception {
    gateway.result = GatewayResult.approved(5_000L, "EGP", "ok");
    AtomicBoolean sawPaid = new AtomicBoolean();
    AtomicBoolean afterCommit = new AtomicBoolean();
    PaymentSettlement settlement = new PaymentSettlement() {
      @Override public String referenceType() { return "DONATION"; }
      @Override public long settle(Payment payment) {
        sawPaid.set(payment.isPaid());
        return 42L;
      }
      @Override public void afterCommit(Payment payment, long recordId) {
        afterCommit.set(recordId == 42L);
      }
    };

    PaymentService settling = new PaymentService(
        conn, gateway, new TransactionManager(conn), settlement);

    PaymentOutcome outcome = settling.pay(request("key-1", 5_000L));

    assertTrue(sawPaid.get());
    assertTrue(afterCommit.get());
    assertEquals(42L, outcome.referenceId());
    assertEquals("DONATION", findPaymentByKey("key-1").getReferenceType());
  }

  private PaymentRequest request(String key, long amountMinor) {
    return new PaymentRequest(key, "DONOR", 7L, amountMinor, "EGP",
        new CashPaymentMethod(), null, "test", null);
  }

  private void savePayment(Payment payment) throws SQLException {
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
  }

  private Payment findPaymentByKey(String key) throws SQLException {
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

  private static class StubGateway implements PaymentGateway {
    private GatewayResult result;
    private PaymentCommand lastCommand;
    private int calls;

    @Override
    public List<PaymentMethod> getAvailableMethods() {
      return List.of(new CashPaymentMethod());
    }

    @Override
    public GatewayResult charge(PaymentCommand command) {
      calls++;
      lastCommand = command;
      return result;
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
