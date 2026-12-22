package com.resala.donation;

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
        assertInstanceOf(OnlineDonation.class, donations.recordDonation("ONLINE", DonationRequest.builder(donor.getId(), 500).build()));
        assertInstanceOf(CheckDonation.class, donations.recordDonation("CHECK", DonationRequest.builder(donor.getId(), 300).check("CHK-1", "NBE").build()));
        assertInstanceOf(InKindDonation.class, donations.recordDonation("IN_KIND", DonationRequest.builder(donor.getId(), 200).goods("Blankets", 10).build()));
        assertThrows(IllegalArgumentException.class, () -> new CheckDonationCreator().record(DonationRequest.builder(donor.getId(), 300).check("", "NBE").build()));
        assertThrows(IllegalArgumentException.class, () -> new OnlineDonationCreator().record(DonationRequest.builder(donor.getId(), 0).build()));
    }

    @Test
    void onlineWaitsForPaymentOtherKindsArePaidAndThanked() {
        Donation online = donations.recordDonation("ONLINE", DonationRequest.builder(donor.getId(), 500).build());
        Donation check = donations.recordDonation("CHECK", DonationRequest.builder(donor.getId(), 300).check("CHK-1", "NBE").build());
        assertEquals(DonationStatus.PENDING, online.getStatus());
        assertEquals(DonationStatus.PAID, check.getStatus());
        assertEquals(1, notifier.inbox(userId).size());

        donations.markPaid(online.getId());
        assertEquals(DonationStatus.PAID, donations.getDonation(online.getId()).getStatus());
        assertEquals(2, notifier.inbox(userId).size());
    }

    @Test
    void theBuilderFillsOnlyWhatWasGiven() {
        DonationRequest check = DonationRequest.builder(7, 300).check("CHK-9", "NBE").campaign(4).build();
        assertEquals(7, check.donorId());
        assertEquals(300, check.amount(), 0.001);
        assertEquals(4, check.campaignEventId());
        assertEquals("CHK-9", check.checkNumber());
        assertEquals("NBE", check.bankName());
        assertNull(check.itemDescription());
        assertEquals(0, check.quantity());

        DonationRequest goods = DonationRequest.builder(7, 50).goods("Rice", 5).build();
        assertEquals("Rice", goods.itemDescription());
        assertEquals(5, goods.quantity());
        assertNull(goods.checkNumber());
        assertEquals(0, goods.campaignEventId());
    }

    @Test
    void theFacadePaysAndThanksInOneCall() {
        Donation online = facade.donate("ONLINE", DonationRequest.builder(donor.getId(), 500).build());
        assertThrows(IllegalArgumentException.class, () -> facade.pay(online.getId(), "CARD", "1234"));
        Payment payment = facade.pay(online.getId(), "CARD", "4111 1111 1111 1111");
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals(DonationStatus.PAID, facade.getDonation(online.getId()).getStatus());
        assertEquals(1, notifier.inbox(userId).size());
        assertTrue(facade.receipt(online.getId(), false, true).getText().contains("Thank you"));
    }

    @Test
    void decoratorsAddTheirSectionsInAnyCombination() {
        Donation d = donations.recordDonation("CHECK", DonationRequest.builder(donor.getId(), 300).check("CHK-1", "NBE").build());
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
        donations.recordDonation("CHECK", DonationRequest.builder(donor.getId(), 1300).check("A", "NBE").build());
        donations.recordDonation("ONLINE", DonationRequest.builder(donor.getId(), 999).build());
        donations.recordDonation("IN_KIND", DonationRequest.builder(donor.getId(), 50).goods("Rice", 5).build());
        donations.recordDonation("CHECK", DonationRequest.builder(other.getId(), 700).check("B", "CIB").build());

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
        Donation pending = donations.recordDonation("ONLINE", DonationRequest.builder(donor.getId(), 500).build());
        assertThrows(IllegalStateException.class, () -> facade.receipt(pending.getId(), true, true));
        assertThrows(IllegalArgumentException.class,
            () -> donations.recordDonation("ONLINE", DonationRequest.builder(donor.getId(), 50).campaign(999).build()));
    }
    @Test
    void markingAnAlreadyPaidDonationAgainIsRefusedAndThanksOnlyOnce() {
        Donation online = donations.recordDonation("ONLINE", DonationRequest.builder(donor.getId(), 500).build());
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
