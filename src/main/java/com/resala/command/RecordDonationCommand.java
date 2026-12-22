package com.resala.command;

import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;

// records a donation, undo deletes it if it's not paid yet
public class RecordDonationCommand implements Command {

    private final DonationService receiver;
    private final String type;
    private final DonationRequest data;
    private Donation donation;

    public RecordDonationCommand(DonationService receiver, String type, DonationRequest data) {
        this.receiver = receiver;
        this.type = type;
        this.data = data;
    }

    @Override
    public void execute() {
        donation = receiver.recordDonation(type, data);
    }

    @Override
    public void undo() {
        receiver.deleteDonation(donation.getId());
    }

    @Override
    public String describe() {
        return "record donation #" + (donation == null ? "?" : donation.getId());
    }

    // donations have no undo button
    @Override
    public String scope() {
        return null;
    }

    public Donation getDonation() {
        return donation;
    }
}
