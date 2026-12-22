package com.resala.beneficiary;

import java.time.LocalDate;

// aid given to a family
public record Distribution(long id, long beneficiaryId, String item, int quantity, LocalDate date) {
}
