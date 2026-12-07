package com.resala.controller;

import com.resala.auth.SecurityContext;
import com.resala.auth.User;
import com.resala.donation.Donation;
import com.resala.donation.DonationFilter;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationService;
import com.resala.model.Donor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DonationController {

  private final DonationService service;

  public DonationController(DonationService service) {
    this.service = service;
  }

  public Donor saveDonor(Donor donor) {
    if (donor != null && donor.getId() != 0) {
      SecurityContext.getInstance().requireAdmin();
    } else {
      SecurityContext.getInstance().requireAuthenticated();
    }
    return service.saveDonor(donor);
  }

  public void archiveDonor(long id) {
    SecurityContext.getInstance().requireAdmin();
    service.archiveDonor(id);
  }

  public void deleteDonation(long id) {
    SecurityContext.getInstance().requireAdmin();
    service.deleteDonation(id);
  }

  public Donation updateDonation(DonationRequest request, long donationId) {
    SecurityContext.getInstance().requireAdmin();
    return service.updateDonation(request, donationId);
  }

  public Donor getDonor(long id) {
    SecurityContext.getInstance().requireAuthenticated();
    return service.getDonor(id);
  }

  public List<Donor> findDonors(String query) {
    SecurityContext.getInstance().requireAuthenticated();
    return service.findActiveDonors(query);
  }

  public Donation recordDonation(DonationRequest request) {
    SecurityContext.getInstance().requireAuthenticated();
    return service.record(request);
  }

  public List<Donation> findDonations(DonationFilter filter) {
    SecurityContext.getInstance().requireAdmin();
    return service.findDonations(filter);
  }

  public List<Donation> getMyDonations() {
    SecurityContext.getInstance().requireAuthenticated();
    User current = SecurityContext.getInstance().getCurrentUser();
    if (current.getEmail() == null || current.getEmail().isBlank()) {
      return List.of();
    }
    List<Donor> matchingDonors = service.findActiveDonors(current.getEmail()).stream()
        .filter(d -> d.getEmail() != null && d.getEmail().equalsIgnoreCase(current.getEmail()))
        .toList();
    List<Donation> results = new ArrayList<>();
    for (Donor donor : matchingDonors) {
      results.addAll(service.findDonations(new DonationFilter(donor.getId(), null, null, null)));
    }
    results.sort(Comparator.comparingLong(Donation::getId).reversed());
    return results;
  }

  public String receipt(long donationId) {
    SecurityContext.getInstance().requireAuthenticated();
    return service.receipt(donationId);
  }

  public String yearlyStatement(long donorId, int year) {
    SecurityContext.getInstance().requireAdmin();
    return service.yearlyStatement(donorId, year);
  }
}
