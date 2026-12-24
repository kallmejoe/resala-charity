package com.resala.controller;

import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.Donor;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;

import java.util.List;

// donations, payments and receipts
// the real controller and its proxy both have these methods
public interface DonationActions {

    Donor myDonor();

    List<Donation> myDonations();

    Donation donate(DonationType type, DonationRequest data);

    Payment pay(long donationId, String method, String details);

    List<PaymentMethod> paymentMethods();

    List<Payment> paymentHistory();

    String receipt(long donationId, boolean tax, boolean thanks);

    String yearlyStatement(long donorId, int year);

    List<Donor> listDonors();

    Donor addDonor(Donor donor);

    void updateDonor(long id, Donor donor);

    void deleteDonor(long id);

    List<Donation> allDonations();

    void cancelDonation(long donationId);

    double totalRaised();
}
