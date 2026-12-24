package com.resala.controller;

import com.resala.auth.SessionManager;
import com.resala.donation.Donation;
import com.resala.donation.DonationFacade;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.Donor;
import com.resala.payment.Payment;

import java.util.List;
import java.util.Map;

// mvc controller: donations, payments and receipts, all through the donation facade
public class DonationController implements Controller {

    public static final List<String> ACTIONS = List.of("myDonor", "myDonations", "donate", "pay", "paymentMethods",
        "paymentHistory", "receipt", "yearlyStatement", "listDonors", "addDonor", "updateDonor", "deleteDonor",
        "allDonations", "cancelDonation", "totalRaised");
    public static final List<String> ADMIN_ONLY = List.of("paymentHistory", "listDonors", "addDonor", "updateDonor",
        "deleteDonor", "allDonations", "cancelDonation", "totalRaised");

    private final DonationFacade donations;
    private final SessionManager session;
    private final ModelSubject model;

    public DonationController(DonationFacade donations, SessionManager session, ModelSubject model) {
        this.donations = donations;
        this.session = session;
        this.model = model;
    }

    @Override
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "myDonor":
                return myDonor();
            case "myDonations":
                return donations.donationsOf(myDonor().getId());
            case "donate":
                DonationRequest data = donationRequest(in);
                requireOwnDonor(data.donorId());
                Donation donation = donations.donate(donationType(in), data);
                model.notifyObservers();
                return donation;
            case "pay":
                long donationId = Input.lng(in, "donationId");
                requireOwnDonor(donations.getDonation(donationId).getDonorId());
                Payment payment = donations.pay(donationId, Input.str(in, "method"), Input.str(in, "details"));
                model.notifyObservers();
                return payment;
            case "paymentMethods":
                return donations.paymentMethods();
            case "paymentHistory":
                return donations.paymentHistory();
            case "receipt":
                long receiptFor = Input.lng(in, "donationId");
                requireOwnDonor(donations.getDonation(receiptFor).getDonorId());
                return donations.receipt(receiptFor, Input.bool(in, "tax"), Input.bool(in, "thanks")).getText();
            case "yearlyStatement":
                long donorId = Input.lng(in, "donorId");
                requireOwnDonor(donorId);
                return donations.yearlyStatement(donorId, Input.integer(in, "year"));
            case "listDonors":
                return donations.listDonors();
            case "addDonor":
                Donor added = donations.addDonor(donor(in, 0));
                model.notifyObservers();
                return added;
            case "updateDonor":
                donations.updateDonor(Input.lng(in, "id"), donor(in, Input.lng(in, "id")));
                model.notifyObservers();
                return null;
            case "deleteDonor":
                donations.deleteDonor(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "allDonations":
                return donations.allDonations();
            case "cancelDonation":
                donations.cancel(Input.lng(in, "donationId"));
                model.notifyObservers();
                return null;
            case "totalRaised":
                return donations.totalRaised();
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    private Donor myDonor() {
        return donations.donorFor(session.getCurrentUser());
    }

    // a user can only use their own donor profile, an admin can use any
    private void requireOwnDonor(long donorId) {
        if (!session.isAdmin() && myDonor().getId() != donorId) {
            throw new IllegalStateException("You can only use your own donor profile.");
        }
    }

    private static DonationType donationType(Map<String, Object> in) {
        String name = Input.str(in, "type");
        for (DonationType type : DonationType.values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown donation type: " + name);
    }

    private static DonationRequest donationRequest(Map<String, Object> in) {
        // the creator for the chosen type reads only the parts it needs
        return new DonationRequest(Input.lng(in, "donorId"), Input.dbl(in, "amount"), Input.lng(in, "campaignEventId"),
            Input.str(in, "checkNumber"), Input.str(in, "bankName"), Input.str(in, "item"), Input.integer(in, "quantity"));
    }

    private static Donor donor(Map<String, Object> in, long id) {
        return new Donor(id, 0, Input.str(in, "name"), Input.str(in, "email"), Input.str(in, "phone"));
    }
}
