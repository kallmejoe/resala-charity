package com.resala.donation;

import java.time.LocalDate;

/** Goods instead of money; amount is the estimated value. */
public class InKindDonation extends Donation {

    private String itemDescription;
    private int quantity;

    public InKindDonation(long donorId, double amount, LocalDate date, long campaignEventId,
                          String itemDescription, int quantity) {
        super(donorId, amount, date, campaignEventId);
        this.itemDescription = itemDescription;
        this.quantity = quantity;
    }

    @Override
    public String describe() {
        return String.format("%d x %s (worth %,.2f EGP)", quantity, itemDescription, getAmount());
    }

    @Override
    public String getType() { return "IN_KIND"; }

    public String getItemDescription() { return itemDescription; }
    public int getQuantity() { return quantity; }
}
