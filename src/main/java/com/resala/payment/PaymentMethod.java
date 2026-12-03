package com.resala.payment;

public interface PaymentMethod {
  String code();
  String displayName();
  double feeRate();

  default boolean requiresToken() { return false; }

  void validate(PaymentCommand cmd);
}
