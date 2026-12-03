package com.resala.payment;

public final class WalletPaymentMethod implements PaymentMethod {
  private static final String TOKEN_PREFIX = "tok_wallet_";

  @Override
  public String code() { return "WALLET"; }

  @Override
  public String displayName() { return "Wallet"; }

  @Override
  public double feeRate() { return 0.015; }

  @Override
  public boolean requiresToken() { return true; }

  @Override
  public void validate(PaymentCommand cmd) {
    String token = cmd == null || cmd.token() == null ? "" : cmd.token().trim();
    if (!token.startsWith(TOKEN_PREFIX) || token.length() <= TOKEN_PREFIX.length()) {
      throw new IllegalArgumentException("Enter a valid wallet payment token before paying by wallet.");
    }
  }
}
