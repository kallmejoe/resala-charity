package com.resala.report;

import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerService;

public class VolunteerReport extends ReportGenerator {

    private final VolunteerService volunteers;

    public VolunteerReport(VolunteerService volunteers) {
        this.volunteers = volunteers;
    }

    @Override
    protected String title() {
        return "VOLUNTEER REPORT";
    }

    @Override
    protected String body() {
        StringBuilder s = new StringBuilder();
        for (Volunteer v : volunteers.listVolunteers()) {
            s.append(String.format("%-25s %4d h  %s%n", v.getName(), v.getTotalHours(),
                v.getTotalHours() >= Certificate.REQUIRED_HOURS ? "certificate earned" : ""));
        }
        return s.isEmpty() ? "No volunteers yet." : s.toString().trim();
    }

    /** Hook override: a list of people needs no money totals. */
    @Override
    protected boolean includeTotals() {
        return false;
    }
}
