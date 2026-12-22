package com.resala.report;

import com.resala.TestDb;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.donation.Donor;
import com.resala.event.EventService;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import com.resala.volunteer.VolunteerService;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

// all reports have the same steps
class ReportTemplateTest {

    @Test
    void sameSkeletonDifferentStepsAndHook() {
        Connection conn = TestDb.fresh();
        DonationService donations = new DonationService(conn, new Notifier(conn, new EmailStrategy()));
        Donor d = donations.addDonor(new Donor(0, 0, "Kareem", null, null));
        donations.recordDonation("CHECK", DonationRequest.builder(d.getId(), 1250).check("C9", "QNB").build());

        String donationReport = new DonationReport(donations).generate();
        String volunteerReport = new VolunteerReport(new VolunteerService(conn, new EventService(conn))).generate();
        String impactReport = new ImpactReport(new BeneficiaryService(conn)).generate();

        for (String r : new String[]{donationReport, volunteerReport, impactReport}) {
            assertTrue(r.startsWith("RESALA CHARITY"));
            assertTrue(r.endsWith("-- end of report --"));
        }
        assertTrue(donationReport.indexOf("DONATION REPORT") < donationReport.indexOf("Total raised"));
        assertTrue(donationReport.contains("Total raised (paid money donations): 1,250.00 EGP"));
        assertFalse(volunteerReport.contains("-".repeat(40)), "hook: volunteer report has no totals section");
        assertTrue(impactReport.contains("Beneficiaries helped: 0"));
    }
}
