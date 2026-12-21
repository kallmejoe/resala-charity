package com.resala.payment;

import java.time.LocalDate;

/** One payment made for a donation through the gateway. */
public class Payment {

    private long id;
    private long donationId;
    private double amount;
    private double fee;
    private String methodName;
    private PaymentStatus status;
    private LocalDate date;

    public Payment(long id, long donationId, double amount, double fee, String methodName,
                   PaymentStatus status, LocalDate date) {
        this.id = id;
        this.donationId = donationId;
        this.amount = amount;
        this.fee = fee;
        this.methodName = methodName;
        this.status = status;
        this.date = date;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getDonationId() { return donationId; }
    public double getAmount() { return amount; }
    public double getFee() { return fee; }
    public String getMethodName() { return methodName; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
    public LocalDate getDate() { return date; }

    public boolean isPaid() {
        return status == PaymentStatus.PAID;
    }

    @Override
    public String toString() {
        return String.format("Payment #%d: %,.2f EGP by %s (fee %,.2f) [%s]", id, amount, methodName, fee, status);
    }
}
