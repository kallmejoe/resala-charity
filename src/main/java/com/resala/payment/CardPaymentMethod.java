package com.resala.payment;

public final class CardPaymentMethod implements PaymentMethod {
  private static final String TOKEN_PREFIX = "tok_card_";

  @Override
  public String code() { return "CARD"; }

  @Override
  public String displayName() { return "Card"; }

  @Override
  public double feeRate() { return 0.0275; }

  @Override
  public boolean requiresToken() { return true; }

  @Override
  public void validate(PaymentCommand cmd) {
    String token = cmd == null || cmd.token() == null ? "" : cmd.token().trim();
    if (!token.startsWith(TOKEN_PREFIX) || token.length() <= TOKEN_PREFIX.length()) {
      throw new IllegalArgumentException("Enter a valid card payment token before paying by card.");
    }
  }
}
