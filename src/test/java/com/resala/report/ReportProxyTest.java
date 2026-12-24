package com.resala.report;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// virtual proxy: the full report is created only when someone reads it
class ReportProxyTest {

    private int timesLoaded = 0;

    private final ReportGenerator heavy = new ReportGenerator() {
        @Override
        protected String title() {
            return "HEAVY REPORT";
        }

        @Override
        protected String body() {
            timesLoaded++;
            return "a lot of data";
        }
    };

    @Test
    void theTitleLoadsNothing() {
        Report report = new ReportProxy("Heavy report", heavy);
        assertEquals("Heavy report", report.getTitle());
        assertEquals(0, timesLoaded);
    }

    @Test
    void theTextIsLoadedOnTheFirstReadAndOnlyOnce() {
        Report report = new ReportProxy("Heavy report", heavy);
        assertTrue(report.getText().contains("a lot of data"));
        assertEquals(1, timesLoaded);
        report.getText();
        assertEquals(1, timesLoaded);
    }

    @Test
    void theProxyGivesTheSameAnswersAsTheFullReport() {
        Report real = new FullReport("Heavy report", heavy);
        assertEquals(1, timesLoaded, "the full report loads right away");
        Report proxy = new ReportProxy("Heavy report", heavy);
        assertEquals(real.getTitle(), proxy.getTitle());
        assertEquals(real.getText(), proxy.getText());
    }
}
