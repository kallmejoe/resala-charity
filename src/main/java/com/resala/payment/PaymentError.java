package com.resala.payment;

public enum PaymentError {
  INVALID_AMOUNT("PAY-003", "Enter an amount greater than zero."),
  INVALID_CURRENCY("PAY-004", "Only EGP is supported."),
  INVALID_STATE("PAY-006", "This payment can no longer change state."),
  AMOUNT_MISMATCH("PAY-007", "The provider returned a different amount."),
  PERSISTENCE_FAILURE("PAY-009", "Payment could not be recorded. Try again."),
  PROVIDER_DECLINED("PAY-101", "Payment was declined."),
  PROVIDER_TIMEOUT("PAY-102", "The payment provider timed out."),
  PROVIDER_UNAVAILABLE("PAY-103", "The payment provider is unavailable.");

  private final String code;
  private final String message;

  PaymentError(String code, String message) {
    this.code = code;
    this.message = message;
  }

  public String code() { return code; }
  public String message() { return message; }
}
