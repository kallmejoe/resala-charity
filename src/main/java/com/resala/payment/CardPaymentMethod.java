package com.resala.payment;

/** Card payments cost 2.75%; details = a 16-digit card number. */
public class CardPaymentMethod implements PaymentMethod {

    @Override
    public String getName() { return "CARD"; }

    @Override
    public double fee(double amount) { return Math.round(amount * 2.75) / 100.0; }

    @Override
    public boolean validate(String details) {
        return details != null && details.replaceAll("[ -]", "").matches("\\d{16}");
    }
}
