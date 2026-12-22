package com.resala.report;

import java.time.LocalDate;

// template method pattern: all reports have the same steps
public abstract class ReportGenerator {

    public final String generate() {
        StringBuilder report = new StringBuilder();
        report.append(header()).append('\n');
        report.append(title()).append('\n');
        report.append("=".repeat(40)).append('\n');
        report.append(body()).append('\n');
        if (includeTotals()) {
            report.append("-".repeat(40)).append('\n').append(totals()).append('\n');
        }
        report.append(footer());
        return report.toString();
    }

    protected String header() {
        return "RESALA CHARITY  |  generated " + LocalDate.now();
    }

    protected abstract String title();

    protected abstract String body();

    protected String footer() {
        return "-- end of report --";
    }

    // subclasses can turn this off
    protected boolean includeTotals() {
        return true;
    }

    protected String totals() {
        return "";
    }
}
