package com.resala.beneficiary;

import java.time.LocalDate;

// a note about how a program helped, rating is 1 to 5
public record ImpactNote(long id, String program, String note, int rating, LocalDate date) {
}
