package com.resala.donation;

import com.resala.TestDb;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DonationPatternsTest {

    private Connection conn;
    private Notifier notifier;
    private DonationService donations;
    private long userId;
    private Donor donor;

    @BeforeEach
    void setUp() {
        conn = TestDb.fresh();
        notifier = new Notifier(conn, new EmailStrategy());
        donations = new DonationService(conn, notifier);
        userId = TestDb.user(conn, "ahmed");
        donor = donations.donorForUser(userId, "Ahmed", "ahmed@test.local");
    }

    @Test
    void factoryMethodCreatesTheRightKindOfDonation() {
        assertInstanceOf(OnlineDonation.class, donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 500)));
        assertInstanceOf(CheckDonation.class, donations.recordDonation("CHECK", DonationRequest.check(donor.getId(), 300, "CHK-1", "NBE")));
        assertInstanceOf(InKindDonation.class, donations.recordDonation("IN_KIND", DonationRequest.inKind(donor.getId(), 200, "Blankets", 10)));
        assertThrows(IllegalArgumentException.class, () -> new CheckDonationCreator().record(DonationRequest.check(donor.getId(), 300, "", "NBE")));
        assertThrows(IllegalArgumentException.class, () -> new OnlineDonationCreator().record(DonationRequest.online(donor.getId(), 0)));
    }

    @Test
    void onlineWaitsForPaymentOtherKindsArePaidAndThanked() {
        Donation online = donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 500));
        Donation check = donations.recordDonation("CHECK", DonationRequest.check(donor.getId(), 300, "CHK-1", "NBE"));
        assertEquals(DonationStatus.PENDING, online.getStatus());
        assertEquals(DonationStatus.PAID, check.getStatus());
        assertEquals(1, notifier.inbox(userId).size());

        donations.markPaid(online.getId());
        assertEquals(DonationStatus.PAID, donations.getDonation(online.getId()).getStatus());
        assertEquals(2, notifier.inbox(userId).size());
    }

    @Test
    void decoratorsAddTheirSectionsInAnyCombination() {
        Donation d = donations.recordDonation("CHECK", DonationRequest.check(donor.getId(), 300, "CHK-1", "NBE"));
        String plain = donations.getReceipt(d.getId(), false, false).getText();
        String both = donations.getReceipt(d.getId(), true, true).getText();
        assertTrue(plain.contains("RECEIPT") && !plain.contains("Tax section"));
        assertTrue(both.startsWith(plain));
        assertTrue(both.contains("Tax section") && both.contains("Thank you"));
        assertInstanceOf(ThankYouReceiptDecorator.class, donations.getReceipt(d.getId(), true, true));
    }

    @Test
    void donationsOfOneDonorAndYearlyStatementTotalsPaidMoneyOnly() {
        Donor other = donations.addDonor(new Donor(0, 0, "Other", null, null));
        donations.recordDonation("CHECK", DonationRequest.check(donor.getId(), 300, "A", "NBE"));
        donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 999));          // pending: not counted
        donations.recordDonation("IN_KIND", DonationRequest.inKind(donor.getId(), 50, "Rice", 5)); // goods: not counted
        donations.recordDonation("CHECK", DonationRequest.check(other.getId(), 700, "B", "CIB"));

        List<Donation> mine = donations.donationsOf(donor.getId());
        assertEquals(3, mine.size());
        for (Donation d : mine) {
            assertEquals(donor.getId(), d.getDonorId());
        }
        String statement = donations.yearlyStatement(donor.getId(), LocalDate.now().getYear());
        assertTrue(statement.endsWith("Total: 300.00 EGP"), statement);
        assertEquals(1000.0, donations.totalRaised(), 0.001);
    }

    @Test
    void receiptOnlyWhenPaidAndCampaignMustExist() {
        Donation pending = donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 500));
        assertThrows(IllegalStateException.class, () -> donations.getReceipt(pending.getId(), true, true));
        assertThrows(IllegalArgumentException.class,
            () -> donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 50).forCampaign(999)));
    }

    @Test
    void notANumberOrInfiniteAmountIsRejectedAndNothingIsSaved() {
        double[] bad = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double amount : bad) {
            try {
                donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), amount));
                fail("expected the amount " + amount + " to be rejected");
            } catch (IllegalArgumentException e) {
                assertTrue(e.getMessage().contains("Amount"), e.getMessage());
            }
        }
        assertEquals(0, donations.allDonations().size());
    }
    @Test
    void amountSmallerThanOnePiastreIsRejectedButOnePiastreIsFine() {
        try {
            donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 0.004));
            fail("expected 0.004 EGP to be rejected");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("0.01"), e.getMessage());
        }
        assertEquals(0, donations.allDonations().size());

        Donation smallest = donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 0.01));
        assertEquals(0.01, donations.getDonation(smallest.getId()).getAmount(), 1e-9);
    }
    @Test
    void recordingWithoutDetailsGivesAClearErrorNotANullPointer() {
        try {
            donations.recordDonation("ONLINE", null);
            fail("expected missing details to be rejected");
        } catch (IllegalArgumentException e) {
            assertEquals("Donation details are required.", e.getMessage());
        }
    }
    @Test
    void markingAnAlreadyPaidDonationAgainIsRefusedAndThanksOnlyOnce() {
        Donation online = donations.recordDonation("ONLINE", DonationRequest.online(donor.getId(), 500));
        donations.markPaid(online.getId());
        assertEquals(1, notifier.inbox(userId).size());

        try {
            donations.markPaid(online.getId());
            fail("expected a second markPaid to be refused");
        } catch (IllegalStateException e) {
            assertEquals("This donation is already paid.", e.getMessage());
        }
        assertEquals(1, notifier.inbox(userId).size());
        assertEquals(DonationStatus.PAID, donations.getDonation(online.getId()).getStatus());
    }
}
