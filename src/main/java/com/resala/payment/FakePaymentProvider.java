package com.resala.payment;

import java.util.concurrent.atomic.AtomicLong;

/**
 * ADAPTER adaptee: a pretend external payment company with an API that does not fit ours
 * (amounts in piastres, method codes, and a text reply instead of true/false).
 */
public class FakePaymentProvider {

    private static final long LIMIT_CENTS = 10_000_000; // the provider declines anything above 100,000 EGP
    private final AtomicLong nextId = new AtomicLong(1000);

    public String makePayment(long cents, String code) {
        if (cents <= 0 || cents > LIMIT_CENTS || code == null || code.isBlank()) {
            return "DECLINED";
        }
        return "APPROVED:" + code + "-" + nextId.incrementAndGet();
    }
}
