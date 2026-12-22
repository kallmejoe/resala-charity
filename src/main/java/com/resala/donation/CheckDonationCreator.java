package com.resala.donation;

import java.time.LocalDate;

public class CheckDonationCreator extends DonationCreator {

    @Override
    protected Donation createDonation(DonationRequest data) {
        if (data.checkNumber() == null || data.checkNumber().isBlank()) {
            throw new IllegalArgumentException("Check number is required.");
        }
        String bank = data.bankName() == null || data.bankName().isBlank() ? "Unknown bank" : data.bankName();
        return new CheckDonation(data.donorId(), data.amount(), LocalDate.now(), data.campaignEventId(),
            data.checkNumber().trim(), bank.trim());
    }
}
