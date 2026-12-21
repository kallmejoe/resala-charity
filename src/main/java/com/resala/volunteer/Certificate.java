package com.resala.volunteer;

import java.time.LocalDate;

/** Volunteer certificate, issued once a volunteer reaches REQUIRED_HOURS verified hours. */
public record Certificate(long volunteerId, int hours, LocalDate issueDate) {

    public static final int REQUIRED_HOURS = 20;

    public String text() {
        return "Certificate of Appreciation\nVolunteer #" + volunteerId + " has given " + hours
            + " hours to Resala (issued " + issueDate + ").";
    }
}
