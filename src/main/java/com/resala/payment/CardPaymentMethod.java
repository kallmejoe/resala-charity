package com.resala.payment;

// needs a 16 digit card number, fee is 2.75%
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
