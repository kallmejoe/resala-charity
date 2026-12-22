package com.resala.donation;

import java.time.LocalDate;
import java.util.UUID;

public class OnlineDonationCreator extends DonationCreator {

    @Override
    protected Donation createDonation(DonationRequest data) {
        String ref = "WEB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new OnlineDonation(data.donorId(), data.amount(), LocalDate.now(), data.campaignEventId(), ref);
    }
}
