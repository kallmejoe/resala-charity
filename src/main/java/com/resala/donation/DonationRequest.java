package com.resala.donation;

// what the user typed in the donation form
// a check uses checkNumber and bankName, goods use itemDescription and quantity
public record DonationRequest(long donorId, double amount, long campaignEventId,
                              String checkNumber, String bankName,
                              String itemDescription, int quantity) {
}
