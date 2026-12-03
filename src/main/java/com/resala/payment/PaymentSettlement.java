package com.resala.payment;

public interface PaymentSettlement {
  String referenceType();
  long settle(Payment payment);
}
