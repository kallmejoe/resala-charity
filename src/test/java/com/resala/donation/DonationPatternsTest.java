package com.resala.donation;

import com.resala.TestDonations;
import com.resala.TestDb;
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
        assertInstanceOf(OnlineDonation.class, donations.recordDonation("ONLINE", TestDonations.online(donor.getId(), 500)));
        assertInstanceOf(CheckDonation.class, donations.recordDonation("CHECK", TestDonations.check(donor.getId(), 300, "CHK-1", "NBE")));
        assertInstanceOf(InKindDonation.class, donations.recordDonation("IN_KIND", TestDonations.inKind(donor.getId(), 200, "Blankets", 10)));
        assertThrows(IllegalArgumentException.class, () -> new CheckDonationCreator().record(TestDonations.check(donor.getId(), 300, "", "NBE")));
        assertThrows(IllegalArgumentException.class, () -> new OnlineDonationCreator().record(TestDonations.online(donor.getId(), 0)));
    }

    @Test
    void onlineWaitsForPaymentOtherKindsArePaidAndThanked() {
        Donation online = donations.recordDonation("ONLINE", TestDonations.online(donor.getId(), 500));
        Donation check = donations.recordDonation("CHECK", TestDonations.check(donor.getId(), 300, "CHK-1", "NBE"));
        assertEquals(DonationStatus.PENDING, online.getStatus());
        assertEquals(DonationStatus.PAID, check.getStatus());
        assertEquals(1, notifier.inbox(userId).size());

        donations.markPaid(online.getId());
        assertEquals(DonationStatus.PAID, donations.getDonation(online.getId()).getStatus());
        assertEquals(2, notifier.inbox(userId).size());
    }

    @Test
    void theFacadePaysAndThanksInOneCall() {
        Donation online = facade.donate("ONLINE", TestDonations.online(donor.getId(), 500));
        assertThrows(IllegalArgumentException.class, () -> facade.pay(online.getId(), "CARD", "1234"));
        Payment payment = facade.pay(online.getId(), "CARD", "4111 1111 1111 1111");
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals(DonationStatus.PAID, facade.getDonation(online.getId()).getStatus());
        assertEquals(1, notifier.inbox(userId).size());
        assertTrue(facade.receipt(online.getId(), false, true).getText().contains("Thank you"));
    }

    @Test
    void decoratorsAddTheirSectionsInAnyCombination() {
        Donation d = donations.recordDonation("CHECK", TestDonations.check(donor.getId(), 300, "CHK-1", "NBE"));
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
        donations.recordDonation("CHECK", TestDonations.check(donor.getId(), 1300, "A", "NBE"));
        donations.recordDonation("ONLINE", TestDonations.online(donor.getId(), 999));
        donations.recordDonation("IN_KIND", TestDonations.inKind(donor.getId(), 50, "Rice", 5));
        donations.recordDonation("CHECK", TestDonations.check(other.getId(), 700, "B", "CIB"));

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
    void receiptOnlyWhenPaidAndCampaignMustExist() {
        Donation pending = donations.recordDonation("ONLINE", TestDonations.online(donor.getId(), 500));
        assertThrows(IllegalStateException.class, () -> facade.receipt(pending.getId(), true, true));
        assertThrows(IllegalArgumentException.class,
            () -> donations.recordDonation("ONLINE", TestDonations.forCampaign(TestDonations.online(donor.getId(), 50), 999)));
    }
    @Test
    void markingAnAlreadyPaidDonationAgainIsRefusedAndThanksOnlyOnce() {
        Donation online = donations.recordDonation("ONLINE", TestDonations.online(donor.getId(), 500));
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
