package com.resala.controller;

import com.resala.admin.NeedType;
import com.resala.beneficiary.Aid;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.ImpactNote;
import com.resala.beneficiary.SharePolicy;

import java.util.List;

// families, giving aid and the share policy
// the real controller and its proxy both have these methods
public interface BeneficiaryActions {

    List<Beneficiary> listBeneficiaries();

    Beneficiary addBeneficiary(Beneficiary data);

    void updateBeneficiary(long id, Beneficiary data);

    void deleteBeneficiary(long id);

    Aid giveAid(long beneficiaryId, String item, int quantity);

    List<Aid> shareAid(String item, int quantity);

    void setPolicy(String name);

    String policyName();

    List<SharePolicy> policies();

    List<Aid> aidHistory(long beneficiaryId);

    ImpactNote addImpactNote(String program, String note, int rating);

    List<NeedType> needTypes();

    String undoAid();

    String nextAidUndo();
}
