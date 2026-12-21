package com.resala.payment;

import com.resala.core.Db;
import com.resala.core.Money;
import com.resala.donation.Donation;
import com.resala.donation.DonationService;
import com.resala.donation.DonationStatus;
import com.resala.donation.OnlineDonation;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

/**
 * Payment module. STRATEGY context for PaymentMethod (setMethod) and ADAPTER client of PaymentGateway.
 * A successful payment marks the donation as paid.
 */
public class PaymentService {

    private final Connection conn;
    private final PaymentGateway gateway;
    private PaymentMethod method;
    private final DonationService donations;

    public PaymentService(Connection conn, PaymentGateway gateway, DonationService donations) {
        this.conn = conn;
        this.gateway = gateway;
        this.donations = donations;
    }

    public void setMethod(PaymentMethod m) {
        this.method = m;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    /** Charges an online donation with the current payment method. A failed charge is saved as FAILED. */
    public Payment pay(long donationId, double amount) {
        if (method == null) {
            throw new IllegalStateException("Choose a payment method first.");
        }
        Donation donation = donations.getDonation(donationId);
        if (!(donation instanceof OnlineDonation)) {
            throw new IllegalStateException("Only online donations are paid through the gateway.");
        }
        if (donation.getStatus() != DonationStatus.PENDING) {
            throw new IllegalStateException("This donation is already " + donation.getStatus().name().toLowerCase() + ".");
        }
        if (Math.abs(amount - donation.getAmount()) > 0.001) {
            throw new IllegalArgumentException(String.format("The amount must be %,.2f EGP.", donation.getAmount()));
        }
        double fee = method.fee(amount);
        boolean approved = gateway.charge(amount + fee, method.getName());
        PaymentStatus status = approved ? PaymentStatus.PAID : PaymentStatus.FAILED;
        LocalDate today = LocalDate.now();
        long id = Db.insert(conn,
            "INSERT INTO payments (donation_id, amount_minor, fee_minor, method_name, status, date) VALUES (?, ?, ?, ?, ?, ?)",
            donationId, Money.toMinor(amount), Money.toMinor(fee), method.getName(), status.name(), today);
        if (approved) {
            donations.markPaid(donationId);
        }
        return new Payment(id, donationId, amount, fee, method.getName(), status, today);
    }

    public List<Payment> history() {
        return Db.list(conn, "SELECT id, donation_id, amount_minor, fee_minor, method_name, status, date FROM payments ORDER BY id DESC",
            rs -> new Payment(rs.getLong(1), rs.getLong(2), Money.fromMinor(rs.getLong(3)), Money.fromMinor(rs.getLong(4)),
                rs.getString(5), PaymentStatus.valueOf(rs.getString(6)), LocalDate.parse(rs.getString(7))));
    }

    public List<PaymentMethod> availableMethods() {
        return List.of(new CashPaymentMethod(), new CardPaymentMethod(), new WalletPaymentMethod());
    }

    public static PaymentMethod methodNamed(String name) {
        String method = name == null ? "" : name.toUpperCase();
        switch (method) {
            case "CARD":
                return new CardPaymentMethod();
            case "WALLET":
                return new WalletPaymentMethod();
            case "CASH":
                return new CashPaymentMethod();
            default:
                throw new IllegalArgumentException("Unknown payment method: " + name);
        }
    }
}
