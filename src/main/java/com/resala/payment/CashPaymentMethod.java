package com.resala.payment;

public final class CashPaymentMethod implements PaymentMethod {
  @Override
  public String code() { return "CASH"; }

  @Override
  public String displayName() { return "Cash"; }

  @Override
  public double feeRate() { return 0.0; }

  @Override
  public void validate(PaymentCommand cmd) {
    // Cash payments do not need a token.
  }
}
