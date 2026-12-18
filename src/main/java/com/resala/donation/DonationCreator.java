package com.resala.donation;

import com.resala.core.Money;

import java.time.LocalDate;

/**
 * FACTORY METHOD creator (like Head First's PizzaStore): record() is the fixed part (like orderPizza()),
 * createDonation() is the factory method each subclass implements (like createPizza()).
 */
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
        if (Money.toMinor(data.amount()) < 1) {
            throw new IllegalArgumentException("Amount must be at least 0.01 EGP.");
        }
        Donation donation = createDonation(data);
        if (donation.getDate() == null) {
            donation.setDate(LocalDate.now());
        }
        return donation;
    }

    protected abstract Donation createDonation(DonationRequest data);
}
