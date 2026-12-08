package com.resala.donation;

import java.util.List;
import java.util.NoSuchElementException;

/** Walks only one donor's donations (used for the yearly statement, CR1). */
public class DonorDonationIterator implements DonationIterator {

    private final List<Donation> donations;
    private final long donorId;
    private int position = 0;

    public DonorDonationIterator(List<Donation> donations, long donorId) {
        this.donations = donations;
        this.donorId = donorId;
    }

    @Override
    public boolean hasNext() {
        while (position < donations.size() && donations.get(position).getDonorId() != donorId) {
            position++;
        }
        return position < donations.size();
    }

    @Override
    public Donation next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        return donations.get(position++);
    }
}
