package com.resala.controller;

import com.resala.auth.SessionManager;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.Donor;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;

import java.util.List;

// protection proxy: checks who is logged in, then calls the real controller
public class DonationControllerProxy implements DonationActions {

    private final DonationActions real;
    private final SessionManager session;

    public DonationControllerProxy(DonationActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public Donor myDonor() {
        session.requireLogin();
        return real.myDonor();
    }

    @Override
    public List<Donation> myDonations() {
        session.requireLogin();
        return real.myDonations();
    }

    @Override
    public Donation donate(DonationType type, DonationRequest data) {
        requireOwnDonor(data.donorId());
        return real.donate(type, data);
    }

    @Override
    public Payment pay(long donationId, String method, String details) {
        requireOwnDonation(donationId);
        return real.pay(donationId, method, details);
    }

    @Override
    public List<PaymentMethod> paymentMethods() {
        session.requireLogin();
        return real.paymentMethods();
    }

    @Override
    public List<Payment> paymentHistory() {
        session.requireAdmin();
        return real.paymentHistory();
    }

    @Override
    public String receipt(long donationId, boolean tax, boolean thanks) {
        requireOwnDonation(donationId);
        return real.receipt(donationId, tax, thanks);
    }

    @Override
    public String yearlyStatement(long donorId, int year) {
        requireOwnDonor(donorId);
        return real.yearlyStatement(donorId, year);
    }

    @Override
    public List<Donor> listDonors() {
        session.requireAdmin();
        return real.listDonors();
    }

    @Override
    public Donor addDonor(Donor donor) {
        session.requireAdmin();
        return real.addDonor(donor);
    }

    @Override
    public void updateDonor(long id, Donor donor) {
        session.requireAdmin();
        real.updateDonor(id, donor);
    }

    @Override
    public void deleteDonor(long id) {
        session.requireAdmin();
        real.deleteDonor(id);
    }

    @Override
    public List<Donation> allDonations() {
        session.requireAdmin();
        return real.allDonations();
    }

    @Override
    public void cancelDonation(long donationId) {
        session.requireAdmin();
        real.cancelDonation(donationId);
    }

    @Override
    public double totalRaised() {
        session.requireAdmin();
        return real.totalRaised();
    }

    // a user can only use their own donor profile, an admin can use any
    private void requireOwnDonor(long donorId) {
        session.requireLogin();
        if (!session.isAdmin() && real.myDonor().getId() != donorId) {
            throw new IllegalStateException("You can only use your own donor profile.");
        }
    }

    private void requireOwnDonation(long donationId) {
        session.requireLogin();
        if (session.isAdmin()) {
            return;
        }
        for (Donation d : real.myDonations()) {
            if (d.getId() == donationId) {
                return;
            }
        }
        throw new IllegalStateException("You can only use your own donations.");
    }
}
