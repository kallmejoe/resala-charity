package com.resala.payment;

/** ADAPTER target: the interface our code wants for charging money. */
public interface PaymentGateway {

    boolean charge(double amount, String methodName);
}
