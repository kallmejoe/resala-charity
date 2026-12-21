package com.resala.payment;

// strategy pattern: each method has its own fee and check
public interface PaymentMethod {

    String getName();

    double fee(double amount);

    boolean validate(String details);
}
