package com.resala.donation;

import java.time.LocalDate;

/** FACTORY METHOD product: every kind of donation is a Donation. */
public abstract class Donation {

    private long id;
    private long donorId;
    private double amount;
    private LocalDate date;
    private DonationStatus status;
    private long campaignEventId;

    protected Donation(long donorId, double amount, LocalDate date, long campaignEventId) {
        this.donorId = donorId;
        this.amount = amount;
        this.date = date;
        this.status = DonationStatus.PENDING;
        this.campaignEventId = campaignEventId;
    }

    /** One line that says what was given, e.g. "Online donation of 500.00 EGP". */
    public abstract String describe();

    /** The type name stored in the database: ONLINE, CHECK or IN_KIND. */
    public abstract String getType();

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getDonorId() { return donorId; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public DonationStatus getStatus() { return status; }
    public void setStatus(DonationStatus status) { this.status = status; }
    public long getCampaignEventId() { return campaignEventId; }

    @Override
    public String toString() {
        return "#" + id + " " + describe() + " [" + status + "]";
    }
}
