package com.resala.payment;

import com.resala.core.Money;

// adapter pattern: makes the fake provider work with our interface
public class FakePaymentGatewayAdapter implements PaymentGateway {

    private final FakePaymentProvider provider;

    public FakePaymentGatewayAdapter(FakePaymentProvider provider) {
        this.provider = provider;
    }

    @Override
    public boolean charge(double amount, String methodName) {
        String reply = provider.makePayment(Money.toMinor(amount), methodName);
        return reply.startsWith("APPROVED");
    }
}
