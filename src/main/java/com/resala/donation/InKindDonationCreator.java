package com.resala.donation;

import java.time.LocalDate;

public class InKindDonationCreator extends DonationCreator {

    @Override
    protected Donation createDonation(DonationRequest data) {
        if (data.itemDescription() == null || data.itemDescription().isBlank()) {
            throw new IllegalArgumentException("Describe the donated items.");
        }
        if (data.quantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be at least 1.");
        }
        return new InKindDonation(data.donorId(), data.amount(), LocalDate.now(), data.campaignEventId(),
            data.itemDescription().trim(), data.quantity());
    }
}
