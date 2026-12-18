package com.resala.payment;

/**
 * ADAPTER adaptee: a pretend external payment company with an API that does not fit ours
 * (amounts in piastres, method codes, and a text reply instead of true/false).
 */
public class FakePaymentProvider {

    private static final long LIMIT_CENTS = 10_000_000; // the provider declines anything above 100,000 EGP
    private long nextId = 1000;

    public String makePayment(long cents, String code) {
        if (cents <= 0 || cents > LIMIT_CENTS || code == null || code.isBlank()) {
            return "DECLINED";
        }
        nextId++;
        return "APPROVED:" + code + "-" + nextId;
    }
}
