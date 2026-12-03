package com.resala.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {

  private Connection conn;
  private StubGateway gateway;
  private PaymentService service;

  @BeforeEach
  void setUp() throws Exception {
    conn = DriverManager.getConnection("jdbc:sqlite::memory:");
    runSchema(conn);
    gateway = new StubGateway();
    service = new PaymentService(conn, gateway, null);
  }

  @AfterEach
  void tearDown() throws Exception {
    if (conn != null && !conn.isClosed()) {
      conn.close();
    }
  }

  @Test
  void gatewayTimeoutMarksPaymentFailed() {
    gateway.result = GatewayResult.failed(PaymentError.PROVIDER_TIMEOUT, "timeout", 50.0, "EGP");

    PaymentOutcome outcome = service.pay("DONOR", 7L, cashCommand(50.0), null);

    assertEquals(PaymentStatus.FAILED, outcome.status());
    assertEquals(PaymentError.PROVIDER_TIMEOUT, outcome.error());
    assertEquals(PaymentStatus.FAILED, service.get(outcome.paymentId()).getStatus());
  }

  @Test
  void definitiveDeclineMarksPaymentFailed() {
    gateway.result = GatewayResult.failed(PaymentError.PROVIDER_DECLINED, "declined", 50.0, "EGP");

    PaymentOutcome outcome = service.pay("DONOR", 7L, cashCommand(50.0), null);

    assertEquals(PaymentStatus.FAILED, outcome.status());
    assertEquals(PaymentError.PROVIDER_DECLINED, outcome.error());
    assertEquals(PaymentStatus.FAILED, service.get(outcome.paymentId()).getStatus());
  }

  @Test
  void gatewayAmountMismatchMarksPaymentFailed() {
    gateway.result = GatewayResult.approved(40.0, "EGP", "ok");

    PaymentOutcome outcome = service.pay("DONOR", 7L, cashCommand(50.0), null);

    assertEquals(PaymentStatus.FAILED, outcome.status());
    assertEquals(PaymentError.AMOUNT_MISMATCH, outcome.error());
  }

  @Test
  void cardPaymentWithoutATokenIsRejectedBeforeTheGateway() {
    PaymentOutcome outcome = service.pay(
        "DONOR", 7L, new PaymentCommand(50.0, "EGP", new CardPaymentMethod(), null, "test"), null);

    assertNull(outcome.status());
    assertEquals(PaymentError.INVALID_STATE, outcome.error());
    assertEquals(0, gateway.calls);
  }

  @Test
  void rejectsInvalidAmountAndCurrencyBeforeTheGateway() {
    PaymentOutcome badAmount = service.pay(
        "DONOR", 7L, cashCommand(0.0), null);
    PaymentOutcome badCurrency = service.pay(
        "DONOR", 7L, new PaymentCommand(50.0, "USD", new CashPaymentMethod(), null, "test"), null);

    assertEquals(PaymentError.INVALID_AMOUNT, badAmount.error());
    assertEquals(PaymentError.INVALID_CURRENCY, badCurrency.error());
    assertEquals(0, gateway.calls);
  }

  @Test
  void forwardsTheCardTokenToTheGatewayAndComputesFee() {
    gateway.result = GatewayResult.approved(100.0, "EGP", "ok");

    PaymentOutcome outcome = service.pay(
        "DONOR",
        7L,
        new PaymentCommand(100.0, "EGP", new CardPaymentMethod(), "tok_card_4242", "test"),
        "Online gift");

    assertEquals("tok_card_4242", gateway.lastCommand.token());
    Payment stored = service.get(outcome.paymentId());
    assertEquals(PaymentStatus.PAID, stored.getStatus());
    assertEquals(100.0, stored.getAmount(), 0.0001);
    assertEquals(2.75, stored.getFee(), 0.0001);
    assertEquals("CARD", stored.getPaymentMethod().code());
  }

  @Test
  void settlementSeesPaidPaymentAndReferenceIsAttached() {
    gateway.result = GatewayResult.approved(50.0, "EGP", "ok");
    AtomicBoolean sawPaid = new AtomicBoolean();
    PaymentSettlement settlement = new PaymentSettlement() {
      @Override public String referenceType() { return "DONATION"; }
      @Override public long settle(Payment payment) {
        sawPaid.set(payment.isPaid());
        return 42L;
      }
    };

    PaymentService settling = new PaymentService(conn, gateway, settlement);

    PaymentOutcome outcome = settling.pay("DONOR", 7L, cashCommand(50.0), null);

    assertTrue(sawPaid.get());
    assertEquals(42L, outcome.referenceId());
    Payment stored = settling.get(outcome.paymentId());
    assertEquals("DONATION", stored.getReferenceType());
    assertEquals(42L, stored.getReferenceId());
  }

  @Test
  void settlementFailureMarksStoredPaymentFailed() {
    gateway.result = GatewayResult.approved(50.0, "EGP", "ok");
    PaymentSettlement failingSettlement = new PaymentSettlement() {
      @Override public String referenceType() { return "DONATION"; }
      @Override public long settle(Payment payment) {
        throw new IllegalArgumentException("Donor not found");
      }
    };
    PaymentService settling = new PaymentService(conn, gateway, failingSettlement);

    PaymentOutcome outcome = settling.pay("DONOR", 7L, cashCommand(50.0), null);

    assertEquals(PaymentStatus.FAILED, outcome.status());
    assertEquals(PaymentError.PERSISTENCE_FAILURE, outcome.error());
    Payment stored = settling.get(outcome.paymentId());
    assertEquals(PaymentStatus.FAILED, stored.getStatus());
    assertEquals(PaymentError.PERSISTENCE_FAILURE, stored.getFailureReason());
    assertNull(stored.getReferenceId());
  }

  @Test
  void historyReturnsPaymentsForPayerNewestFirst() {
    gateway.result = GatewayResult.approved(25.0, "EGP", "ok");
    PaymentOutcome first = service.pay("DONOR", 7L, cashCommand(25.0), null);
    gateway.result = GatewayResult.approved(75.0, "EGP", "ok");
    PaymentOutcome second = service.pay("DONOR", 7L, cashCommand(75.0), null);
    gateway.result = GatewayResult.approved(10.0, "EGP", "ok");
    service.pay("DONOR", 99L, cashCommand(10.0), null);

    List<Payment> donorHistory = service.history("DONOR", 7L);

    assertEquals(2, donorHistory.size());
    assertEquals(second.paymentId(), donorHistory.get(0).getId());
    assertEquals(first.paymentId(), donorHistory.get(1).getId());
    assertThrows(IllegalArgumentException.class, () -> service.get(9999L));
  }

  private static PaymentCommand cashCommand(double amount) {
    return new PaymentCommand(amount, "EGP", new CashPaymentMethod(), null, "test");
  }

  private static class StubGateway implements PaymentGateway {
    private GatewayResult result;
    private PaymentCommand lastCommand;
    private int calls;

    @Override
    public List<PaymentMethod> getAvailableMethods() {
      return List.of(new CashPaymentMethod(), new CardPaymentMethod(), new WalletPaymentMethod());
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
      try (Statement st = conn.createStatement()) {
        st.execute(sql.trim());
      }
    }
  }
}
