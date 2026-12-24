package com.resala.report;

// the heavy one: it loads all its data when it is created
public class FullReport implements Report {

    private final String title;
    private final String text;

    public FullReport(String title, ReportGenerator generator) {
        this.title = title;
        this.text = generator.generate();
    }

    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public String getText() {
        return text;
    }
}
