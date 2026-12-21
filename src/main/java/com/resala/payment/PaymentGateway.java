package com.resala.payment;

// adapter pattern: the interface we want
public interface PaymentGateway {

    boolean charge(double amount, String methodName);
}
