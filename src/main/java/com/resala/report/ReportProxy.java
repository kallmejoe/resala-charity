package com.resala.report;

// virtual proxy: stands in for the full report, and creates it the first time someone reads it
public class ReportProxy implements Report {

    private final String title;
    private final ReportGenerator generator;
    private FullReport real;

    public ReportProxy(String title, ReportGenerator generator) {
        this.title = title;
        this.generator = generator;
    }

    // the title is known, so nothing is loaded
    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public String getText() {
        if (real == null) {
            real = new FullReport(title, generator);
        }
        return real.getText();
    }
}
