package com.resala.payment;

// needs an 11 digit phone number that starts with 01, fee is 1.5%
public class WalletPaymentMethod implements PaymentMethod {

    @Override
    public String getName() { return "WALLET"; }

    @Override
    public double fee(double amount) { return Math.round(amount * 1.5) / 100.0; }

    @Override
    public boolean validate(String details) {
        return details != null && details.replaceAll("\\s", "").matches("01\\d{9}");
    }
}
