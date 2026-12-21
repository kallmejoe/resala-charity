package com.resala.donation;

/** DECORATOR concrete component: the plain receipt that decorators wrap. */
public class BasicReceipt extends Receipt {

    private final Donation donation;
    private final String donorName;

    public BasicReceipt(Donation donation, String donorName) {
        this.donation = donation;
        this.donorName = donorName;
    }

    @Override
    public String getText() {
        return "RESALA CHARITY - RECEIPT\n"
            + "Receipt no: R-" + donation.getId() + "\n"
            + "Donor: " + donorName + "\n"
            + "Date: " + donation.getDate() + "\n"
            + "Donation: " + donation.describe() + "\n"
            + "Status: " + donation.getStatus();
    }
}
