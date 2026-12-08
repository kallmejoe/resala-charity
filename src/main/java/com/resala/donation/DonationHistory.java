package com.resala.donation;

import java.util.ArrayList;
import java.util.List;

/** ITERATOR concrete aggregate (like Head First's DinerMenu): stores donations and creates iterators. */
public class DonationHistory implements DonationCollection {

    private final List<Donation> donations;

    public DonationHistory(List<Donation> donations) {
        this.donations = new ArrayList<>(donations);
    }

    @Override
    public DonationIterator createIterator() {
        return new AllDonationsIterator(donations);
    }

    public DonationIterator createDonorIterator(long donorId) {
        return new DonorDonationIterator(donations, donorId);
    }

    void add(Donation donation) {
        donations.add(donation);
    }

    void remove(long donationId) {
        donations.removeIf(d -> d.getId() == donationId);
    }
}
