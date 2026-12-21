package com.resala.payment;

// fake payment company, its methods don't match our interface
public class FakePaymentProvider {

    // refuses more than 100,000 egp
    private static final long LIMIT_CENTS = 10_000_000;
    private long nextId = 1000;

    public String makePayment(long cents, String code) {
        if (cents <= 0 || cents > LIMIT_CENTS || code == null || code.isBlank()) {
            return "DECLINED";
        }
        nextId++;
        return "APPROVED:" + code + "-" + nextId;
    }
}
