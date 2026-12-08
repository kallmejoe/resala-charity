package com.resala.donation;

import java.util.UUID;

public class OnlineDonationCreator extends DonationCreator {

    @Override
    protected Donation createDonation(DonationRequest data) {
        String ref = data.transactionRef() != null ? data.transactionRef()
            : "WEB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new OnlineDonation(data.donorId(), data.amount(), data.date(), data.campaignEventId(), ref);
    }
}
