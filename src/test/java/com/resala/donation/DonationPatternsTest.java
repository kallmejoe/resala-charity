package com.resala.donation;

import com.resala.TestDb;
import com.resala.core.Db;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.Payment;
import com.resala.payment.PaymentService;
import com.resala.payment.PaymentStatus;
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
    private DonationFacade facade;
    private long userId;
    private Donor donor;

    @BeforeEach
    void setUp() {
        conn = TestDb.fresh();
        notifier = new Notifier(conn, new EmailStrategy());
        donations = new DonationService(conn, notifier);
        PaymentService payments = new PaymentService(conn, new FakePaymentGatewayAdapter(new FakePaymentProvider()), donations);
        facade = new DonationFacade(donations, payments);
        userId = TestDb.user(conn, "ahmed");
        donor = donations.donorForUser(userId, "Ahmed", "ahmed@test.local");
    }

    @Test
    void factoryMethodCreatesTheRightKindOfDonation() {
        assertInstanceOf(OnlineDonation.class, donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0)));
        assertInstanceOf(CheckDonation.class, donations.recordDonation(DonationType.CHECK, new DonationRequest(donor.getId(), 300, 0, "CHK-1", "NBE", null, 0)));
        assertInstanceOf(InKindDonation.class, donations.recordDonation(DonationType.IN_KIND, new DonationRequest(donor.getId(), 200, 0, null, null, "Blankets", 10)));
        assertThrows(IllegalArgumentException.class, () -> new CheckDonationCreator().record(new DonationRequest(donor.getId(), 300, 0, "", "NBE", null, 0)));
        assertThrows(IllegalArgumentException.class, () -> new OnlineDonationCreator().record(new DonationRequest(donor.getId(), 0, 0, null, null, null, 0)));
    }

    @Test
    void onlineWaitsForPaymentOtherKindsArePaidAndThanked() {
        Donation online = donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0));
        Donation check = donations.recordDonation(DonationType.CHECK, new DonationRequest(donor.getId(), 300, 0, "CHK-1", "NBE", null, 0));
        assertEquals(DonationStatus.PENDING, online.getStatus());
        assertEquals(DonationStatus.PAID, check.getStatus());
        assertEquals(1, notifier.inbox(userId).size());

        donations.markPaid(online.getId());
        assertEquals(DonationStatus.PAID, donations.getDonation(online.getId()).getStatus());
        assertEquals(2, notifier.inbox(userId).size());
    }

    @Test
    void theFacadePaysAndThanksInOneCall() {
        Donation online = facade.donate(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0));
        assertThrows(IllegalArgumentException.class, () -> facade.pay(online.getId(), "CARD", "1234"));
        Payment payment = facade.pay(online.getId(), "CARD", "4111 1111 1111 1111");
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals(DonationStatus.PAID, facade.getDonation(online.getId()).getStatus());
        assertEquals(1, notifier.inbox(userId).size());
        assertTrue(facade.receipt(online.getId(), false, true).getText().contains("Thank you"));
    }

    @Test
    void decoratorsAddTheirSectionsInAnyCombination() {
        Donation d = donations.recordDonation(DonationType.CHECK, new DonationRequest(donor.getId(), 300, 0, "CHK-1", "NBE", null, 0));
        String plain = facade.receipt(d.getId(), false, false).getText();
        String both = facade.receipt(d.getId(), true, true).getText();
        assertTrue(plain.contains("RECEIPT") && !plain.contains("Tax section"));
        assertTrue(both.startsWith(plain));
        assertTrue(both.contains("Tax section") && both.contains("Thank you"));
        assertInstanceOf(ThankYouReceiptDecorator.class, facade.receipt(d.getId(), true, true));
    }

    @Test
    void donationsOfOneDonorAndYearlyStatementTotalsPaidMoneyOnly() {
        Donor other = donations.addDonor(new Donor(0, 0, "Other", null, null));
        donations.recordDonation(DonationType.CHECK, new DonationRequest(donor.getId(), 1300, 0, "A", "NBE", null, 0));
        donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 999, 0, null, null, null, 0));
        donations.recordDonation(DonationType.IN_KIND, new DonationRequest(donor.getId(), 50, 0, null, null, "Rice", 5));
        donations.recordDonation(DonationType.CHECK, new DonationRequest(other.getId(), 700, 0, "B", "CIB", null, 0));

        List<Donation> mine = donations.donationsOf(donor.getId());
        assertEquals(3, mine.size());
        for (Donation d : mine) {
            assertEquals(donor.getId(), d.getDonorId());
        }
        String statement = donations.yearlyStatement(donor.getId(), LocalDate.now().getYear());
        assertTrue(statement.endsWith("Total: 1,300.00 EGP"), statement);
        assertTrue(statement.contains("Check #A from NBE for 1,300.00 EGP"), statement);
        assertEquals(2000.0, donations.totalRaised(), 0.001);
    }

    @Test
    void amountMustBeARealNumber() {
        for (double amount : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class,
                () -> donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), amount, 0, null, null, null, 0)));
        }
        assertTrue(donations.allDonations().isEmpty());
    }

    @Test
    void yearlyStatementShowsOnlyTheChosenYear() {
        int thisYear = LocalDate.now().getYear();
        Donation old = donations.recordDonation(DonationType.CHECK, new DonationRequest(donor.getId(), 400, 0, "OLD", "NBE", null, 0));
        Db.update(conn, "UPDATE donations SET donation_date = ? WHERE id = ?", (thisYear - 1) + "-06-01", old.getId());
        donations.recordDonation(DonationType.CHECK, new DonationRequest(donor.getId(), 300, 0, "NEW", "NBE", null, 0));

        String lastYear = donations.yearlyStatement(donor.getId(), thisYear - 1);
        assertTrue(lastYear.contains("Check #OLD") && !lastYear.contains("Check #NEW"), lastYear);
        assertTrue(lastYear.endsWith("Total: 400.00 EGP"), lastYear);
    }

    @Test
    void receiptOnlyWhenPaidAndCampaignMustExist() {
        Donation pending = donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0));
        assertThrows(IllegalStateException.class, () -> facade.receipt(pending.getId(), true, true));
        assertThrows(IllegalArgumentException.class,
            () -> donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 50, 999, null, null, null, 0)));
    }
    @Test
    void markingAnAlreadyPaidDonationAgainIsRefusedAndThanksOnlyOnce() {
        Donation online = donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0));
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
