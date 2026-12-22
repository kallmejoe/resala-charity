package com.resala.donation;

import com.resala.core.Db;
import com.resala.core.Money;
import com.resala.notification.Notifier;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// saves donations and makes receipts
public class DonationService {

    private final Connection conn;
    private final Notifier notifier;
    private final Map<String, DonationCreator> creators = Map.of(
        "ONLINE", new OnlineDonationCreator(),
        "CHECK", new CheckDonationCreator(),
        "IN_KIND", new InKindDonationCreator());

    public DonationService(Connection conn, Notifier notifier) {
        this.conn = conn;
        this.notifier = notifier;
    }

    public Donor addDonor(Donor data) {
        requireName(data.getName());
        long id = Db.insert(conn, "INSERT INTO donors (user_id, name, email, phone) VALUES (?, ?, ?, ?)",
            data.getUserId() > 0 ? data.getUserId() : null, data.getName().trim(), data.getEmail(), data.getPhone());
        data.setId(id);
        return data;
    }

    public void updateDonor(long id, Donor data) {
        requireName(data.getName());
        if (Db.update(conn, "UPDATE donors SET name = ?, email = ?, phone = ? WHERE id = ?",
                data.getName().trim(), data.getEmail(), data.getPhone(), id) == 0) {
            throw new IllegalArgumentException("Donor #" + id + " not found.");
        }
    }

    public void deleteDonor(long id) {
        if (Db.count(conn, "SELECT COUNT(*) FROM donations WHERE donor_id = ?", id) > 0) {
            throw new IllegalStateException("This donor has donations and cannot be deleted.");
        }
        if (Db.update(conn, "DELETE FROM donors WHERE id = ?", id) == 0) {
            throw new IllegalArgumentException("Donor #" + id + " not found.");
        }
    }

    public Donor getDonor(long id) {
        return Db.one(conn, "SELECT id, user_id, name, email, phone FROM donors WHERE id = ?", DonationService::donor, id)
            .orElseThrow(() -> new IllegalArgumentException("Donor #" + id + " not found."));
    }

    public List<Donor> listDonors() {
        return Db.list(conn, "SELECT id, user_id, name, email, phone FROM donors ORDER BY name", DonationService::donor);
    }

    // makes a donor profile the first time a user donates
    public Donor donorForUser(long userId, String name, String email) {
        return Db.one(conn, "SELECT id, user_id, name, email, phone FROM donors WHERE user_id = ?", DonationService::donor, userId)
            .orElseGet(() -> addDonor(new Donor(0, userId, name, email, null)));
    }

    // type is ONLINE, CHECK or IN_KIND
    public Donation recordDonation(String type, DonationRequest data) {
        DonationCreator creator = creators.get(type == null ? "" : type.toUpperCase());
        if (creator == null) {
            throw new IllegalArgumentException("Unknown donation type: " + type);
        }
        getDonor(data.donorId());
        if (data.campaignEventId() > 0
                && Db.count(conn, "SELECT COUNT(*) FROM events WHERE id = ?", data.campaignEventId()) == 0) {
            throw new IllegalArgumentException("Campaign event #" + data.campaignEventId() + " not found.");
        }
        Donation donation = creator.record(data);
        // checks and goods are already received, online ones still need to be paid
        if (!(donation instanceof OnlineDonation)) {
            donation.setStatus(DonationStatus.PAID);
        }
        save(donation);
        if (donation.getStatus() == DonationStatus.PAID) {
            thank(donation);
        }
        return donation;
    }

    public void markPaid(long donationId) {
        Donation donation = getDonation(donationId);
        if (donation.getStatus() == DonationStatus.CANCELLED) {
            throw new IllegalStateException("A cancelled donation cannot be paid.");
        }
        if (donation.getStatus() == DonationStatus.PAID) {
            throw new IllegalStateException("This donation is already paid.");
        }
        donation.setStatus(DonationStatus.PAID);
        Db.update(conn, "UPDATE donations SET status = 'PAID' WHERE id = ?", donationId);
        thank(donation);
    }

    public void cancel(long donationId) {
        Donation donation = getDonation(donationId);
        if (donation.getStatus() != DonationStatus.PENDING) {
            throw new IllegalStateException("Only pending donations can be cancelled.");
        }
        donation.setStatus(DonationStatus.CANCELLED);
        Db.update(conn, "UPDATE donations SET status = 'CANCELLED' WHERE id = ?", donationId);
    }

    // adds the tax and thank you parts if asked
    public Receipt getReceipt(long id, boolean tax, boolean thanks) {
        Donation donation = getDonation(id);
        if (donation.getStatus() != DonationStatus.PAID) {
            throw new IllegalStateException("A receipt is given once the donation is paid.");
        }
        Receipt receipt = new BasicReceipt(donation, getDonor(donation.getDonorId()).getName());
        if (tax) {
            receipt = new TaxReceiptDecorator(receipt);
        }
        if (thanks) {
            receipt = new ThankYouReceiptDecorator(receipt);
        }
        return receipt;
    }

    public String yearlyStatement(long donorId, int year) {
        Donor donor = getDonor(donorId);
        StringBuilder text = new StringBuilder("YEARLY STATEMENT " + year + "\nDonor: " + donor.getName() + "\n");
        // add in piastres to avoid rounding errors
        long totalMinor = 0;
        for (Donation d : donationsOf(donorId)) {
            if (d.getDate().getYear() == year && d.getStatus() == DonationStatus.PAID && !(d instanceof InKindDonation)) {
                text.append(d.getDate()).append("  ").append(d.describe()).append('\n');
                totalMinor += Money.toMinor(d.getAmount());
            }
        }
        return text.append(String.format("Total: %,.2f EGP", Money.fromMinor(totalMinor))).toString();
    }

    // goods are not counted
    public double totalRaised() {
        long totalMinor = 0;
        for (Donation d : allDonations()) {
            if (d.getStatus() == DonationStatus.PAID && !(d instanceof InKindDonation)) {
                totalMinor += Money.toMinor(d.getAmount());
            }
        }
        return Money.fromMinor(totalMinor);
    }

    public Donation getDonation(long id) {
        return Db.one(conn, SELECT_DONATION + " WHERE id = ?", DonationService::donation, id)
            .orElseThrow(() -> new IllegalArgumentException("Donation #" + id + " not found."));
    }

    public List<Donation> donationsOf(long donorId) {
        return Db.list(conn, SELECT_DONATION + " WHERE donor_id = ? ORDER BY donation_date, id", DonationService::donation, donorId);
    }

    public List<Donation> allDonations() {
        return Db.list(conn, SELECT_DONATION + " ORDER BY donation_date, id", DonationService::donation);
    }

    // used by undo, paid donations can't be deleted
    public void deleteDonation(long id) {
        if (getDonation(id).getStatus() == DonationStatus.PAID) {
            throw new IllegalStateException("A paid donation cannot be removed.");
        }
        Db.update(conn, "DELETE FROM payments WHERE donation_id = ?", id);
        Db.update(conn, "DELETE FROM donations WHERE id = ?", id);
    }

    private void thank(Donation donation) {
        Donor donor = getDonor(donation.getDonorId());
        String text = "Thank you, " + donor.getName() + "! We received your " + donation.describe() + ".";
        if (donor.getUserId() > 0) {
            notifier.send(donor.getUserId(), text);
        } else if (donor.getEmail() != null && !donor.getEmail().isBlank()) {
            notifier.sendToAddress(donor.getEmail(), text);
        }
    }

    private void save(Donation d) {
        String transactionRef = d instanceof OnlineDonation o ? o.getTransactionRef() : null;
        String checkNumber = d instanceof CheckDonation c ? c.getCheckNumber() : null;
        String bankName = d instanceof CheckDonation c ? c.getBankName() : null;
        String item = d instanceof InKindDonation k ? k.getItemDescription() : null;
        Integer quantity = d instanceof InKindDonation k ? k.getQuantity() : null;
        long id = Db.insert(conn, """
                INSERT INTO donations (donor_id, donation_type, amount_minor, donation_date, status, campaign_event_id,
                                       transaction_ref, check_number, bank_name, item_description, quantity)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            d.getDonorId(), d.getType(), Money.toMinor(d.getAmount()), d.getDate(), d.getStatus().name(),
            d.getCampaignEventId() > 0 ? d.getCampaignEventId() : null, transactionRef, checkNumber, bankName, item, quantity);
        d.setId(id);
    }

    private static final String SELECT_DONATION =
        "SELECT id, donor_id, donation_type, amount_minor, donation_date, status, campaign_event_id, "
        + "transaction_ref, check_number, bank_name, item_description, quantity FROM donations";

    private static Donation donation(ResultSet rs) throws SQLException {
        long donorId = rs.getLong("donor_id");
        double amount = Money.fromMinor(rs.getLong("amount_minor"));
        LocalDate date = LocalDate.parse(rs.getString("donation_date"));
        long campaign = rs.getLong("campaign_event_id");
        String type = rs.getString("donation_type");
        Donation d;
        if (type.equals("CHECK")) {
            d = new CheckDonation(donorId, amount, date, campaign, rs.getString("check_number"), rs.getString("bank_name"));
        } else if (type.equals("IN_KIND")) {
            d = new InKindDonation(donorId, amount, date, campaign, rs.getString("item_description"), rs.getInt("quantity"));
        } else {
            d = new OnlineDonation(donorId, amount, date, campaign, rs.getString("transaction_ref"));
        }
        d.setId(rs.getLong("id"));
        d.setStatus(DonationStatus.valueOf(rs.getString("status")));
        return d;
    }

    private static Donor donor(ResultSet rs) throws SQLException {
        return new Donor(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5));
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required.");
        }
    }
}
