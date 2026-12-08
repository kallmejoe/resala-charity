package com.resala.payment;

import com.resala.core.Money;

/** ADAPTER (like Head First's TurkeyAdapter): looks like a PaymentGateway, talks to the FakePaymentProvider. */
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
