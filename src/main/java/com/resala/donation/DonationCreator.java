package com.resala.donation;

// factory method pattern: each subclass creates its own type of donation
public abstract class DonationCreator {

    public Donation record(DonationRequest data) {
        if (data == null) {
            throw new IllegalArgumentException("Donation details are required.");
        }
        if (data.donorId() <= 0) {
            throw new IllegalArgumentException("Choose a donor.");
        }
        if (Double.isNaN(data.amount()) || Double.isInfinite(data.amount())) {
            throw new IllegalArgumentException("Amount must be a real number.");
        }
        if (data.amount() <= 0) {
            throw new IllegalArgumentException("Amount must be more than zero.");
        }
        return createDonation(data);
    }

    protected abstract Donation createDonation(DonationRequest data);
}
