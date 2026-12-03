package com.resala.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaymentMethodStrategyTest {

  private final CardPaymentMethod card = new CardPaymentMethod();
  private final WalletPaymentMethod wallet = new WalletPaymentMethod();
  private final CashPaymentMethod cash = new CashPaymentMethod();

  @Test
  void cardStrategyRequiresValidCardTokenPrefix() {
    card.validate(new PaymentCommand(50.0, "EGP", card, "tok_card_4242", "test"));

    assertThrows(IllegalArgumentException.class,
        () -> card.validate(new PaymentCommand(50.0, "EGP", card, null, "test")));
    assertThrows(IllegalArgumentException.class,
        () -> card.validate(new PaymentCommand(50.0, "EGP", card, "tok_card_", "test")));
    assertThrows(IllegalArgumentException.class,
        () -> card.validate(new PaymentCommand(50.0, "EGP", card, "tok_wallet_5678", "test")));
  }

  @Test
  void walletStrategyRequiresValidWalletTokenPrefix() {
    wallet.validate(new PaymentCommand(50.0, "EGP", wallet, "tok_wallet_5678", "test"));

    assertThrows(IllegalArgumentException.class,
        () -> wallet.validate(new PaymentCommand(50.0, "EGP", wallet, null, "test")));
    assertThrows(IllegalArgumentException.class,
        () -> wallet.validate(new PaymentCommand(50.0, "EGP", wallet, "tok_wallet_", "test")));
    assertThrows(IllegalArgumentException.class,
        () -> wallet.validate(new PaymentCommand(50.0, "EGP", wallet, "tok_card_4242", "test")));
  }

  @Test
  void cashStrategyNeedsNoToken() {
    assertFalse(cash.requiresToken());
    assertEquals(0.0, cash.feeRate());
    cash.validate(new PaymentCommand(50.0, "EGP", cash, null, "test"));
  }

  @Test
  void adapterTranslatesCommandsAndProviderStatusCodes() {
    FakePaymentGatewayAdapter adapter = new FakePaymentGatewayAdapter(new FakePaymentProvider(0));

    assertEquals(3, adapter.getAvailableMethods().size());

    GatewayResult approved = adapter.charge(
        new PaymentCommand(50.01, "EGP", card, "tok_card_4242", "Online donation"));
    assertTrue(approved.approved());
    assertEquals(50.01, approved.amount());

    GatewayResult declined = adapter.charge(
        new PaymentCommand(50.00, "EGP", cash, null, "Insufficient funds demo"));
    assertFalse(declined.approved());
    assertEquals(PaymentError.PROVIDER_DECLINED, declined.failureReason());

    GatewayResult timeout = adapter.charge(
        new PaymentCommand(50.05, "EGP", wallet, "tok_wallet_5678", "Timeout demo"));
    assertFalse(timeout.approved());
    assertEquals(PaymentError.PROVIDER_TIMEOUT, timeout.failureReason());

    GatewayResult unavailable = adapter.charge(
        new PaymentCommand(50.07, "EGP", card, "tok_card_4242", "Unavailable demo"));
    assertFalse(unavailable.approved());
    assertEquals(PaymentError.PROVIDER_UNAVAILABLE, unavailable.failureReason());
  }
}
