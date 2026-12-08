package com.resala.payment;

public class CashPaymentMethod implements PaymentMethod {

    @Override
    public String getName() { return "CASH"; }

    @Override
    public double fee(double amount) { return 0; }

    @Override
    public boolean validate(String details) { return true; }
}
