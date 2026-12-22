package com.resala.donation;

// what the user typed in the donation form
public record DonationRequest(long donorId, double amount, long campaignEventId,
                              String checkNumber, String bankName,
                              String itemDescription, int quantity) {

    // builder pattern: start with the donor and the amount, then add only what this kind of donation needs
    public static Builder builder(long donorId, double amount) {
        return new Builder(donorId, amount);
    }

    public static class Builder {

        private final long donorId;
        private final double amount;
        private long campaignEventId;
        private String checkNumber;
        private String bankName;
        private String itemDescription;
        private int quantity;

        private Builder(long donorId, double amount) {
            this.donorId = donorId;
            this.amount = amount;
        }

        // the event this donation is for (0 means none)
        public Builder campaign(long eventId) {
            this.campaignEventId = eventId;
            return this;
        }

        // only for a check
        public Builder check(String number, String bank) {
            this.checkNumber = number;
            this.bankName = bank;
            return this;
        }

        // only for goods
        public Builder goods(String item, int quantity) {
            this.itemDescription = item;
            this.quantity = quantity;
            return this;
        }

        public DonationRequest build() {
            return new DonationRequest(donorId, amount, campaignEventId, checkNumber, bankName, itemDescription, quantity);
        }
    }
}
