package com.resala.controller;

import com.resala.auth.SessionManager;
import com.resala.donation.Donation;
import com.resala.donation.DonationFacade;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.Donor;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;

import java.util.List;

// mvc controller: donations, payments and receipts, all through the donation facade
public class DonationController implements DonationActions {

    private final DonationFacade donations;
    private final SessionManager session;
    private final ModelSubject model;

    public DonationController(DonationFacade donations, SessionManager session, ModelSubject model) {
        this.donations = donations;
        this.session = session;
        this.model = model;
    }

    @Override
    public Donor myDonor() {
        return donations.donorFor(session.getCurrentUser());
    }

    @Override
    public List<Donation> myDonations() {
        return donations.donationsOf(myDonor().getId());
    }

    @Override
    public Donation donate(DonationType type, DonationRequest data) {
        Donation donation = donations.donate(type, data);
        model.notifyObservers();
        return donation;
    }

    @Override
    public Payment pay(long donationId, String method, String details) {
        Payment payment = donations.pay(donationId, method, details);
        model.notifyObservers();
        return payment;
    }

    @Override
    public List<PaymentMethod> paymentMethods() {
        return donations.paymentMethods();
    }

    @Override
    public List<Payment> paymentHistory() {
        return donations.paymentHistory();
    }

    @Override
    public String receipt(long donationId, boolean tax, boolean thanks) {
        return donations.receipt(donationId, tax, thanks).getText();
    }

    @Override
    public String yearlyStatement(long donorId, int year) {
        return donations.yearlyStatement(donorId, year);
    }

    @Override
    public List<Donor> listDonors() {
        return donations.listDonors();
    }

    @Override
    public Donor addDonor(Donor donor) {
        Donor added = donations.addDonor(donor);
        model.notifyObservers();
        return added;
    }

    @Override
    public void updateDonor(long id, Donor donor) {
        donations.updateDonor(id, donor);
        model.notifyObservers();
    }

    @Override
    public void deleteDonor(long id) {
        donations.deleteDonor(id);
        model.notifyObservers();
    }

    @Override
    public List<Donation> allDonations() {
        return donations.allDonations();
    }

    @Override
    public void cancelDonation(long donationId) {
        donations.cancel(donationId);
        model.notifyObservers();
    }

    @Override
    public double totalRaised() {
        return donations.totalRaised();
    }
}
