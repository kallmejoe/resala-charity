package com.resala.donation;

import com.resala.model.DonationType;
import com.resala.payment.Payment;
import com.resala.payment.PaymentSettlement;
import java.time.LocalDate;

public class DonationPaymentSettlement implements PaymentSettlement {

  private final DonationService donations;

  public DonationPaymentSettlement(DonationService donations) {
    this.donations = donations;
  }

  @Override
  public String referenceType() {
    return "DONATION";
  }

  @Override
  public long settle(Payment payment) {
    if (!"DONOR".equalsIgnoreCase(payment.getPayerType())) {
      throw new IllegalArgumentException("Payment is not for a donor");
    }
    long amountMinor = Math.round(payment.getAmount() * 100.0);
    String reference = payment.getId() > 0 ? "PAY-" + payment.getId() : null;
    DonationRequest request = new DonationRequest(
        payment.getPayerId(),
        DonationType.ONLINE,
        amountMinor,
        null,
        null,
        null,
        reference,
        LocalDate.now(),
        payment.getNotes());
    return donations.recordConfirmed(request, payment).getId();
  }
}
