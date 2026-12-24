package com.resala.controller;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.donation.DonationService;
import com.resala.report.DonationReport;
import com.resala.report.ImpactReport;
import com.resala.report.Report;
import com.resala.report.ReportProxy;
import com.resala.report.VolunteerReport;
import com.resala.volunteer.VolunteerService;

// mvc controller: the reports on the dashboard
public class ReportController implements ReportActions {

    private final DonationService donations;
    private final VolunteerService volunteers;
    private final BeneficiaryService beneficiaries;

    public ReportController(DonationService donations, VolunteerService volunteers, BeneficiaryService beneficiaries) {
        this.donations = donations;
        this.volunteers = volunteers;
        this.beneficiaries = beneficiaries;
    }

    // virtual proxy: a report loads its data only when someone opens it
    @Override
    public Report donationReport() {
        return new ReportProxy("Donation report", new DonationReport(donations));
    }

    @Override
    public Report volunteerReport() {
        return new ReportProxy("Volunteer report", new VolunteerReport(volunteers));
    }

    @Override
    public Report impactReport() {
        return new ReportProxy("Impact report", new ImpactReport(beneficiaries));
    }
}
