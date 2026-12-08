package com.resala.payment;

/** Mobile-wallet payments cost 1.5%; details = an Egyptian mobile number (11 digits starting with 01). */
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
