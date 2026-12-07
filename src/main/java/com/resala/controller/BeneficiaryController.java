package com.resala.controller;

import com.resala.auth.SecurityContext;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.Distribution;
import com.resala.beneficiary.policy.DistributionPolicy;
import com.resala.model.Beneficiary;
import com.resala.model.NeedType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class BeneficiaryController {

  private final BeneficiaryService service;

  public BeneficiaryController(BeneficiaryService service) {
    this.service = service;
  }

  public Beneficiary add(Beneficiary b) {
    SecurityContext.getInstance().requireAdmin();
    return service.add(b);
  }

  public Beneficiary update(Beneficiary b) {
    SecurityContext.getInstance().requireAdmin();
    return service.update(b);
  }

  public Beneficiary getBeneficiary(long id) {
    SecurityContext.getInstance().requireAdmin();
    return service.getBeneficiary(id);
  }

  public List<Beneficiary> listBeneficiaries() {
    SecurityContext.getInstance().requireAdmin();
    return service.findAll();
  }

  public void delete(long id) {
    SecurityContext.getInstance().requireAdmin();
    service.delete(id);
  }

  public Distribution recordDistribution(
      long beneficiaryId,
      Long donationId,
      String itemDescription,
      int quantity,
      LocalDate distributionDate,
      String notes
  ) {
    SecurityContext.getInstance().requireAdmin();
    return service.recordDistribution(beneficiaryId, donationId, itemDescription, quantity, distributionDate, notes);
  }

  public List<Distribution> getDistributionHistory(long beneficiaryId) {
    SecurityContext.getInstance().requireAdmin();
    return service.getDistributionHistory(beneficiaryId);
  }

  public void setDistributionPolicy(DistributionPolicy policy) {
    SecurityContext.getInstance().requireAdmin();
    service.setDistributionPolicy(policy);
  }

  public DistributionPolicy getDistributionPolicy() {
    SecurityContext.getInstance().requireAdmin();
    return service.getDistributionPolicy();
  }

  public Map<Beneficiary, Integer> previewDistribution(int totalItems) {
    SecurityContext.getInstance().requireAdmin();
    return service.previewDistribution(totalItems);
  }

  public List<Distribution> distributeByPolicy(
      String itemDescription,
      int totalItems,
      Long donationId,
      LocalDate distributionDate,
      String notes
  ) {
    SecurityContext.getInstance().requireAdmin();
    return service.distributeByPolicy(itemDescription, totalItems, donationId, distributionDate, notes);
  }

  public List<NeedType> listNeedTypes() {
    SecurityContext.getInstance().requireAdmin();
    return service.listNeedTypes();
  }

  public NeedType getNeedType(int id) {
    SecurityContext.getInstance().requireAdmin();
    return service.getNeedType(id);
  }

  public NeedType addNeedType(String name) {
    SecurityContext.getInstance().requireAdmin();
    return service.addNeedType(name);
  }

  public NeedType updateNeedType(int id, String name) {
    SecurityContext.getInstance().requireAdmin();
    return service.updateNeedType(id, name);
  }

  public void deleteNeedType(int id) {
    SecurityContext.getInstance().requireAdmin();
    service.deleteNeedType(id);
  }

  public void setImpactScore(long beneficiaryId, int score) {
    SecurityContext.getInstance().requireAdmin();
    service.setImpactScore(beneficiaryId, score);
  }
}
