package com.resala.donation;

import java.time.LocalDate;

// what the user typed in the donation form
public record DonationRequest(long donorId, double amount, LocalDate date, long campaignEventId,
                              String transactionRef, String checkNumber, String bankName,
                              String itemDescription, int quantity) {
}
