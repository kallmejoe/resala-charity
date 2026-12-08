package com.resala.donation;

/** ITERATOR (like Head First's Iterator): walk donations without knowing how they are stored. */
public interface DonationIterator {

    boolean hasNext();

    Donation next();
}
