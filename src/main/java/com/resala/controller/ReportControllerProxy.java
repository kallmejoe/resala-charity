package com.resala.controller;

import com.resala.auth.SessionManager;
import com.resala.report.Report;

// protection proxy: checks who is logged in, then calls the real controller
public class ReportControllerProxy implements ReportActions {

    private final ReportActions real;
    private final SessionManager session;

    public ReportControllerProxy(ReportActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public Report donationReport() {
        session.requireAdmin();
        return real.donationReport();
    }

    @Override
    public Report volunteerReport() {
        session.requireAdmin();
        return real.volunteerReport();
    }

    @Override
    public Report impactReport() {
        session.requireAdmin();
        return real.impactReport();
    }
}
