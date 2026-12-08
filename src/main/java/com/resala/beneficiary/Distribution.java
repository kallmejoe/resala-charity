package com.resala.beneficiary;

import java.time.LocalDate;

/** One handout: what a beneficiary received, how many, and when (optionally from a donation). */
public record Distribution(long id, long beneficiaryId, Long donationId, String item, int quantity, LocalDate date) {
}
