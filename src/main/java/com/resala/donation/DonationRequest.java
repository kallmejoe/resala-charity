package com.resala.donation;

import java.time.LocalDate;

// what the user typed in the donation form
public record DonationRequest(long donorId, double amount, LocalDate date, long campaignEventId,
                              String transactionRef, String checkNumber, String bankName,
                              String itemDescription, int quantity) {

    public static DonationRequest online(long donorId, double amount) {
        return new DonationRequest(donorId, amount, LocalDate.now(), 0, null, null, null, null, 0);
    }

    public static DonationRequest check(long donorId, double amount, String checkNumber, String bankName) {
        return new DonationRequest(donorId, amount, LocalDate.now(), 0, null, checkNumber, bankName, null, 0);
    }

    public static DonationRequest inKind(long donorId, double value, String item, int quantity) {
        return new DonationRequest(donorId, value, LocalDate.now(), 0, null, null, null, item, quantity);
    }

    public DonationRequest forCampaign(long eventId) {
        return new DonationRequest(donorId, amount, date, eventId, transactionRef, checkNumber, bankName,
            itemDescription, quantity);
    }
}
