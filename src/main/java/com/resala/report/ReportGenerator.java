package com.resala.report;

import java.time.LocalDate;

/**
 * TEMPLATE METHOD (like Head First's CaffeineBeverage): generate() is the fixed recipe
 * header -> title -> body -> totals -> footer. Subclasses fill in title() and body();
 * includeTotals() is a hook they may override.
 */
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

    /** Hook: show the totals section? Yes by default. */
    protected boolean includeTotals() {
        return true;
    }

    protected String totals() {
        return "";
    }
}
