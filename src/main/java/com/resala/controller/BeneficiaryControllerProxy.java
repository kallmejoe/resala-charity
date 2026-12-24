package com.resala.controller;

import com.resala.admin.NeedType;
import com.resala.auth.SessionManager;
import com.resala.beneficiary.Aid;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.ImpactNote;
import com.resala.beneficiary.SharePolicy;

import java.util.List;

// protection proxy: checks who is logged in, then calls the real controller
public class BeneficiaryControllerProxy implements BeneficiaryActions {

    private final BeneficiaryActions real;
    private final SessionManager session;

    public BeneficiaryControllerProxy(BeneficiaryActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public List<Beneficiary> listBeneficiaries() {
        session.requireAdmin();
        return real.listBeneficiaries();
    }

    @Override
    public Beneficiary addBeneficiary(Beneficiary data) {
        session.requireAdmin();
        return real.addBeneficiary(data);
    }

    @Override
    public void updateBeneficiary(long id, Beneficiary data) {
        session.requireAdmin();
        real.updateBeneficiary(id, data);
    }

    @Override
    public void deleteBeneficiary(long id) {
        session.requireAdmin();
        real.deleteBeneficiary(id);
    }

    @Override
    public Aid giveAid(long beneficiaryId, String item, int quantity) {
        session.requireAdmin();
        return real.giveAid(beneficiaryId, item, quantity);
    }

    @Override
    public List<Aid> shareAid(String item, int quantity) {
        session.requireAdmin();
        return real.shareAid(item, quantity);
    }

    @Override
    public void setPolicy(String name) {
        session.requireAdmin();
        real.setPolicy(name);
    }

    @Override
    public String policyName() {
        session.requireLogin();
        return real.policyName();
    }

    @Override
    public List<SharePolicy> policies() {
        session.requireLogin();
        return real.policies();
    }

    @Override
    public List<Aid> aidHistory(long beneficiaryId) {
        session.requireAdmin();
        return real.aidHistory(beneficiaryId);
    }

    @Override
    public ImpactNote addImpactNote(String program, String note, int rating) {
        session.requireAdmin();
        return real.addImpactNote(program, note, rating);
    }

    @Override
    public List<NeedType> needTypes() {
        session.requireLogin();
        return real.needTypes();
    }

    @Override
    public String undoAid() {
        session.requireAdmin();
        return real.undoAid();
    }

    @Override
    public String nextAidUndo() {
        session.requireAdmin();
        return real.nextAidUndo();
    }
}
