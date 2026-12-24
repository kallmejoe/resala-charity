package com.resala.payment;

import com.resala.TestDb;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.Donation;
import com.resala.donation.DonationService;
import com.resala.donation.DonationStatus;
import com.resala.donation.Donor;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

class PaymentModuleTest {

    private DonationService donations;
    private PaymentService payments;
    private Donor donor;

    @BeforeEach
    void setUp() {
        Connection conn = TestDb.fresh();
        donations = new DonationService(conn, new Notifier(conn, new EmailStrategy()));
        payments = new PaymentService(conn, new FakePaymentGatewayAdapter(new FakePaymentProvider()), donations);
        donor = donations.addDonor(new Donor(0, 0, "Sara", "sara@test.local", null));
    }

    @Test
    void strategiesHaveTheirOwnFeesAndChecks() {
        assertEquals(0, new CashPaymentMethod().fee(500), 1e-9);
        assertEquals(13.75, new CardPaymentMethod().fee(500), 1e-9);
        assertEquals(7.5, new WalletPaymentMethod().fee(500), 1e-9);
        assertTrue(new CardPaymentMethod().validate("4111 1111 1111 1111"));
        assertFalse(new CardPaymentMethod().validate("1234"));
        assertTrue(new WalletPaymentMethod().validate("01012345678"));
        assertFalse(new WalletPaymentMethod().validate("12345"));
    }

    @Test
    void adapterTranslatesToTheProvider() {
        PaymentGateway gateway = new FakePaymentGatewayAdapter(new FakePaymentProvider());
        assertTrue(gateway.charge(500, "CARD"));
        assertFalse(gateway.charge(200_000, "CARD"));
    }

    @Test
    void successfulPaymentMarksTheDonationPaid() {
        Donation d = donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0));
        payments.setMethod(new CardPaymentMethod());
        Payment p = payments.pay(d.getId(), 500);
        assertTrue(p.isPaid());
        assertEquals(13.75, p.getFee(), 1e-9);
        assertEquals(DonationStatus.PAID, donations.getDonation(d.getId()).getStatus());
        assertEquals(1, payments.history().size());
        assertThrows(IllegalStateException.class, () -> payments.pay(d.getId(), 500));
    }

    @Test
    void declinedPaymentIsSavedAndDonationStaysPending() {
        Donation d = donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 150_000, 0, null, null, null, 0));
        payments.setMethod(new WalletPaymentMethod());
        Payment p = payments.pay(d.getId(), 150_000);
        assertEquals(PaymentStatus.FAILED, p.getStatus());
        assertEquals(DonationStatus.PENDING, donations.getDonation(d.getId()).getStatus());
    }

    @Test
    void needsAMethodAndTheRightAmount() {
        Donation d = donations.recordDonation(DonationType.ONLINE, new DonationRequest(donor.getId(), 500, 0, null, null, null, 0));
        assertThrows(IllegalStateException.class, () -> payments.pay(d.getId(), 500));
        payments.setMethod(new CashPaymentMethod());
        assertThrows(IllegalArgumentException.class, () -> payments.pay(d.getId(), 499));
    }
}
