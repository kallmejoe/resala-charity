package com.resala.report;

import com.resala.donation.Donation;
import com.resala.donation.DonationService;

public class DonationReport extends ReportGenerator {

    private final DonationService donations;

    public DonationReport(DonationService donations) {
        this.donations = donations;
    }

    @Override
    protected String title() {
        return "DONATION REPORT";
    }

    @Override
    protected String body() {
        StringBuilder s = new StringBuilder();
        for (Donation d : donations.allDonations()) {
            s.append(d.getDate()).append("  ").append(d).append('\n');
        }
        return s.isEmpty() ? "No donations yet." : s.toString().trim();
    }

    @Override
    protected String totals() {
        return String.format("Total raised (paid money donations): %,.2f EGP", donations.totalRaised());
    }
}
