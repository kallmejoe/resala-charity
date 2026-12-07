package com.resala.controller;

import com.resala.auth.SecurityContext;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import com.resala.payment.PaymentOutcome;
import com.resala.payment.PaymentRequest;
import com.resala.payment.PaymentService;
import java.util.List;

public class PaymentController {

  private final PaymentService payments;

  public PaymentController(PaymentService payments) {
    this.payments = payments;
  }

  public List<PaymentMethod> availableMethods() {
    SecurityContext.getInstance().requireAuthenticated();
    return payments.availableMethods();
  }

  public PaymentOutcome payDonation(
      long donorId, long amountMinor, PaymentMethod method, String paymentToken,
      String idempotencyKey, String notes) {
    SecurityContext.getInstance().requireAuthenticated();
    return payments.pay(new PaymentRequest(
        idempotencyKey, "DONOR", donorId, amountMinor, "EGP", method, paymentToken,
        "Online donation", notes));
  }

  public Payment getPayment(long paymentId) {
    SecurityContext.getInstance().requireAuthenticated();
    return payments.get(paymentId);
  }

  public List<Payment> listPayments() {
    SecurityContext.getInstance().requireAdmin();
    return payments.listPayments();
  }
}
