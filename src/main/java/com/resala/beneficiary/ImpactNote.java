package com.resala.beneficiary;

import java.time.LocalDate;

/** An evaluation of a program's impact on beneficiaries (rating 1-5). */
public record ImpactNote(long id, String program, String note, int rating, LocalDate date) {
}
