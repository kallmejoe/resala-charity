package com.resala.donation;

/** ITERATOR aggregate (like Head First's Menu): anything that can hand out a DonationIterator. */
public interface DonationCollection {

    DonationIterator createIterator();
}
