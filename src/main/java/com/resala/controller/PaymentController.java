package com.resala.controller;

import com.resala.payment.Payment;
import com.resala.payment.PaymentCommand;
import com.resala.payment.PaymentMethod;
import com.resala.payment.PaymentOutcome;
import com.resala.payment.PaymentService;
import java.util.List;

public class PaymentController {

  private final PaymentService payments;

  public PaymentController(PaymentService payments) {
    this.payments = payments;
  }

  public List<PaymentMethod> availableMethods() {
    return payments.availableMethods();
  }

  public PaymentOutcome payDonation(
      long donorId, double amount, PaymentMethod method, String paymentToken, String notes) {
    return payments.pay(
        "DONOR",
        donorId,
        new PaymentCommand(amount, "EGP", method, paymentToken, "Online donation"),
        notes);
  }

  public Payment getPayment(long paymentId) {
    return payments.get(paymentId);
  }

  public List<Payment> listPayments() {
    return payments.listPayments();
  }
}
