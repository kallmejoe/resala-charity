package com.resala.donation;

import java.time.LocalDate;

public class CheckDonation extends Donation {

    private String checkNumber;
    private String bankName;

    public CheckDonation(long donorId, double amount, LocalDate date, long campaignEventId,
                         String checkNumber, String bankName) {
        super(donorId, amount, date, campaignEventId);
        this.checkNumber = checkNumber;
        this.bankName = bankName;
    }

    @Override
    public String describe() {
        return String.format("Check #%s from %s for %,.2f EGP", checkNumber, bankName, getAmount());
    }

    @Override
    public DonationType getType() { return DonationType.CHECK; }

    public String getCheckNumber() { return checkNumber; }
    public String getBankName() { return bankName; }
}
