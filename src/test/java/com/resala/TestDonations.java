package com.resala;

import com.resala.donation.DonationRequest;

import java.time.LocalDate;

// short ways to fill a donation form in the tests
public final class TestDonations {

    private TestDonations() {}

    public static DonationRequest online(long donorId, double amount) {
        return new DonationRequest(donorId, amount, LocalDate.now(), 0, null, null, null, null, 0);
    }

    public static DonationRequest check(long donorId, double amount, String checkNumber, String bankName) {
        return new DonationRequest(donorId, amount, LocalDate.now(), 0, null, checkNumber, bankName, null, 0);
    }

    public static DonationRequest inKind(long donorId, double value, String item, int quantity) {
        return new DonationRequest(donorId, value, LocalDate.now(), 0, null, null, null, item, quantity);
    }

    public static DonationRequest forCampaign(DonationRequest r, long eventId) {
        return new DonationRequest(r.donorId(), r.amount(), r.date(), eventId, r.transactionRef(), r.checkNumber(),
            r.bankName(), r.itemDescription(), r.quantity());
    }
}
