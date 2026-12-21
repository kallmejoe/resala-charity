package com.resala.donation;

import java.time.LocalDate;

public class OnlineDonation extends Donation {

    private String transactionRef;

    public OnlineDonation(long donorId, double amount, LocalDate date, long campaignEventId, String transactionRef) {
        super(donorId, amount, date, campaignEventId);
        this.transactionRef = transactionRef;
    }

    @Override
    public String describe() {
        return String.format("Online donation of %,.2f EGP", getAmount());
    }

    @Override
    public String getType() { return "ONLINE"; }

    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String transactionRef) { this.transactionRef = transactionRef; }
}
