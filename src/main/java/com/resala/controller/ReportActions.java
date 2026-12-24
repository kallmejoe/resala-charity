package com.resala.controller;

import com.resala.report.Report;

// the reports on the dashboard
// the real controller and its proxy both have these methods
public interface ReportActions {

    Report donationReport();

    Report volunteerReport();

    Report impactReport();
}
