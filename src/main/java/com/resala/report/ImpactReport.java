package com.resala.report;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.ImpactNote;

public class ImpactReport extends ReportGenerator {

    private final BeneficiaryService beneficiaries;

    public ImpactReport(BeneficiaryService beneficiaries) {
        this.beneficiaries = beneficiaries;
    }

    @Override
    protected String title() {
        return "PROGRAM IMPACT REPORT";
    }

    @Override
    protected String body() {
        StringBuilder s = new StringBuilder();
        for (ImpactNote n : beneficiaries.listImpactNotes()) {
            s.append(n.date()).append("  ").append(n.program()).append(" (").append(n.rating()).append("/5): ")
                .append(n.note()).append('\n');
        }
        return s.isEmpty() ? "No impact notes yet." : s.toString().trim();
    }

    @Override
    protected String totals() {
        return beneficiaries.impactSummary();
    }
}
