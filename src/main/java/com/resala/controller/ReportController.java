package com.resala.controller;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.donation.DonationService;
import com.resala.report.DonationReport;
import com.resala.report.ImpactReport;
import com.resala.report.ReportGenerator;
import com.resala.report.VolunteerReport;
import com.resala.volunteer.VolunteerService;

import java.util.List;
import java.util.Map;

// mvc controller: the reports on the dashboard
public class ReportController implements Controller {

    public static final List<String> ACTIONS = List.of("report");
    public static final List<String> ADMIN_ONLY = List.of("report");

    private final DonationService donations;
    private final VolunteerService volunteers;
    private final BeneficiaryService beneficiaries;

    public ReportController(DonationService donations, VolunteerService volunteers, BeneficiaryService beneficiaries) {
        this.donations = donations;
        this.volunteers = volunteers;
        this.beneficiaries = beneficiaries;
    }

    @Override
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "report":
                return reportFor(Input.str(in, "type")).generate();
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    // template method pattern: every report runs the same steps
    private ReportGenerator reportFor(String type) {
        String name = type == null ? "" : type.toUpperCase();
        if (name.equals("DONATIONS")) {
            return new DonationReport(donations);
        } else if (name.equals("VOLUNTEERS")) {
            return new VolunteerReport(volunteers);
        } else if (name.equals("IMPACT")) {
            return new ImpactReport(beneficiaries);
        }
        throw new IllegalArgumentException("Unknown report type: " + type + " (use DONATIONS, VOLUNTEERS or IMPACT).");
    }
}
