package com.resala.donation;

import com.resala.auth.User;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import com.resala.payment.PaymentService;

import java.util.List;

// facade pattern: one simple way into donations, payments and receipts
public class DonationFacade {

    private final DonationService donations;
    private final PaymentService payments;

    public DonationFacade(DonationService donations, PaymentService payments) {
        this.donations = donations;
        this.payments = payments;
    }

    // type is ONLINE, CHECK or IN_KIND (factory method makes the right one)
    public Donation donate(DonationType type, DonationRequest data) {
        return donations.recordDonation(type, data);
    }

    // one call does it all: picks the payment method (strategy), checks the details,
    // charges through the gateway (adapter), marks the donation paid and thanks the donor
    public Payment pay(long donationId, String methodName, String details) {
        PaymentMethod method = PaymentService.methodNamed(methodName);
        if (!method.validate(details)) {
            throw new IllegalArgumentException("The " + method.getName().toLowerCase() + " details are not valid.");
        }
        Donation donation = donations.getDonation(donationId);
        payments.setMethod(method);
        return payments.pay(donationId, donation.getAmount());
    }

    // decorator pattern: adds the tax and thank you parts if asked
    public Receipt receipt(long donationId, boolean tax, boolean thanks) {
        Donation donation = donations.getDonation(donationId);
        if (donation.getStatus() != DonationStatus.PAID) {
            throw new IllegalStateException("A receipt is given once the donation is paid.");
        }
        Receipt receipt = new BasicReceipt(donation, donations.getDonor(donation.getDonorId()).getName());
        if (tax) {
            receipt = new TaxReceiptDecorator(receipt);
        }
        if (thanks) {
            receipt = new ThankYouReceiptDecorator(receipt);
        }
        return receipt;
    }

    public String yearlyStatement(long donorId, int year) {
        return donations.yearlyStatement(donorId, year);
    }

    public void cancel(long donationId) {
        donations.cancel(donationId);
    }

    // makes a donor profile the first time a user donates
    public Donor donorFor(User user) {
        return donations.donorForUser(user.getId(), user.getUsername(), user.getEmail());
    }

    public Donation getDonation(long id) {
        return donations.getDonation(id);
    }

    public List<Donation> donationsOf(long donorId) {
        return donations.donationsOf(donorId);
    }

    public List<Donation> allDonations() {
        return donations.allDonations();
    }

    public double totalRaised() {
        return donations.totalRaised();
    }

    public List<Donor> listDonors() {
        return donations.listDonors();
    }

    public Donor addDonor(Donor donor) {
        return donations.addDonor(donor);
    }

    public void updateDonor(long id, Donor donor) {
        donations.updateDonor(id, donor);
    }

    public void deleteDonor(long id) {
        donations.deleteDonor(id);
    }

    public List<Payment> paymentHistory() {
        return payments.history();
    }

    public List<PaymentMethod> paymentMethods() {
        return payments.availableMethods();
    }
}
