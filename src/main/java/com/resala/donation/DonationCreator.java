package com.resala.donation;

import java.time.LocalDate;

// factory method pattern: each subclass creates its own type of donation
public abstract class DonationCreator {

    public Donation record(DonationRequest data) {
        if (data == null) {
            throw new IllegalArgumentException("Donation details are required.");
        }
        if (data.donorId() <= 0) {
            throw new IllegalArgumentException("Choose a donor.");
        }
        if (data.amount() <= 0) {
            throw new IllegalArgumentException("Amount must be more than zero.");
        }
        Donation donation = createDonation(data);
        if (donation.getDate() == null) {
            donation.setDate(LocalDate.now());
        }
        return donation;
    }

    protected abstract Donation createDonation(DonationRequest data);
}
