package com.resala.donation;

import java.util.List;
import java.util.NoSuchElementException;

public class AllDonationsIterator implements DonationIterator {

    private final List<Donation> donations;
    private int position = 0;

    public AllDonationsIterator(List<Donation> donations) {
        this.donations = donations;
    }

    @Override
    public boolean hasNext() {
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
