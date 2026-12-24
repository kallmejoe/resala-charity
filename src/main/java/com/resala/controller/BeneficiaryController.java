package com.resala.controller;

import com.resala.admin.NeedType;
import com.resala.beneficiary.Aid;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.ImpactNote;
import com.resala.beneficiary.SharePolicy;
import com.resala.command.CommandManager;
import com.resala.command.GiveAidCommand;

import java.util.List;

// mvc controller: families, giving aid and the share policy
public class BeneficiaryController implements BeneficiaryActions {

    private final BeneficiaryService beneficiaries;
    // command pattern: this page has its own undo list
    private final CommandManager commands;
    private final ModelSubject model;

    public BeneficiaryController(BeneficiaryService beneficiaries, CommandManager commands, ModelSubject model) {
        this.beneficiaries = beneficiaries;
        this.commands = commands;
        this.model = model;
    }

    @Override
    public List<Beneficiary> listBeneficiaries() {
        return beneficiaries.listBeneficiaries();
    }

    @Override
    public Beneficiary addBeneficiary(Beneficiary data) {
        Beneficiary added = beneficiaries.addBeneficiary(data);
        model.notifyObservers();
        return added;
    }

    @Override
    public void updateBeneficiary(long id, Beneficiary data) {
        beneficiaries.updateBeneficiary(id, data);
        model.notifyObservers();
    }

    @Override
    public void deleteBeneficiary(long id) {
        beneficiaries.deleteBeneficiary(id);
        model.notifyObservers();
    }

    @Override
    public Aid giveAid(long beneficiaryId, String item, int quantity) {
        GiveAidCommand cmd = new GiveAidCommand(beneficiaries, beneficiaryId, item, quantity);
        commands.run(cmd);
        model.notifyObservers();
        return cmd.getAid();
    }

    @Override
    public List<Aid> shareAid(String item, int quantity) {
        List<Aid> given = beneficiaries.shareAid(item, quantity);
        model.notifyObservers();
        return given;
    }

    // strategy pattern: the admin picks how items are split
    @Override
    public void setPolicy(String name) {
        beneficiaries.setPolicy(policyNamed(name));
        model.notifyObservers();
    }

    @Override
    public String policyName() {
        return beneficiaries.getPolicy().getName();
    }

    @Override
    public List<SharePolicy> policies() {
        return beneficiaries.availablePolicies();
    }

    @Override
    public List<Aid> aidHistory(long beneficiaryId) {
        return beneficiaries.history(beneficiaryId);
    }

    @Override
    public ImpactNote addImpactNote(String program, String note, int rating) {
        ImpactNote saved = beneficiaries.addImpactNote(program, note, rating);
        model.notifyObservers();
        return saved;
    }

    @Override
    public List<NeedType> needTypes() {
        return beneficiaries.listNeedTypes();
    }

    @Override
    public String undoAid() {
        String undone = commands.undo();
        model.notifyObservers();
        return undone;
    }

    @Override
    public String nextAidUndo() {
        return commands.peek();
    }

    private SharePolicy policyNamed(String name) {
        for (SharePolicy p : beneficiaries.availablePolicies()) {
            if (p.getName().equalsIgnoreCase(name)) {
                return p;
            }
        }
        throw new IllegalArgumentException("Unknown policy: " + name);
    }
}
