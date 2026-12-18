package com.resala.payment;

/** STRATEGY: how a payment is made (cash, card, wallet). Each method has its own fee and check. */
public interface PaymentMethod {

    String getName();

    double fee(double amount);

    /** Checks the payment details the user typed (card number, wallet phone...). */
    boolean validate(String details);
}
