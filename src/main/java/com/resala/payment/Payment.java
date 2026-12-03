package com.resala.payment;

import java.time.Instant;
import java.util.Objects;

public final class Payment {

  private long id;
  private final String payerType;
  private final long payerId;
  private final double amount;
  private final double fee;
  private final String currency;
  private final PaymentMethod paymentMethod;

  private PaymentStatus status;
  private String referenceType;
  private Long referenceId;
  private PaymentError failureReason;
  private String failureMessage;
  private String notes;

  private final Instant createdAt;
  private Instant updatedAt;
  private Instant paidAt;

  private Payment(String payerType, long payerId, double amount, double fee, String currency,
                  PaymentMethod paymentMethod, String notes, Instant now) {
    this.payerType = payerType;
    this.payerId = payerId;
    this.amount = amount;
    this.fee = fee;
    this.currency = currency;
    this.paymentMethod = paymentMethod;
    this.notes = notes;
    this.status = PaymentStatus.PENDING;
    this.createdAt = Objects.requireNonNull(now, "now");
    this.updatedAt = now;
  }

  public static Payment createPending(String payerType, long payerId, double amount, String currency,
                                      PaymentMethod paymentMethod, String notes) {
    if (payerType == null || payerType.isBlank()) throw new IllegalArgumentException("payerType is required");
    if (payerId <= 0) throw new IllegalArgumentException("payerId must be positive");
    if (!Double.isFinite(amount) || amount <= 0) {
      throw new IllegalArgumentException("Enter an amount greater than zero.");
    }
    if (!"EGP".equals(currency)) {
      throw new IllegalArgumentException("Only EGP is supported.");
    }
    if (paymentMethod == null) throw new IllegalArgumentException("paymentMethod is required");

    double fee = Math.round(amount * paymentMethod.feeRate() * 100.0) / 100.0;
    Payment payment = new Payment(payerType, payerId, amount, fee, currency, paymentMethod, notes, Instant.now());
    payment.validate();
    return payment;
  }

  public static Payment restore(
      long id, String payerType, long payerId, Long referenceId, String referenceType,
      double amount, double fee, String currency, PaymentMethod paymentMethod,
      PaymentStatus status, PaymentError failureReason, String failureMessage, String notes,
      Instant createdAt, Instant updatedAt, Instant paidAt) {

    Payment payment = new Payment(payerType, payerId, amount, fee, currency, paymentMethod, notes, createdAt);
    payment.id = id;
    payment.status = Objects.requireNonNull(status, "status");
    payment.referenceType = referenceType;
    payment.referenceId = referenceId;
    payment.failureReason = failureReason;
    payment.failureMessage = failureMessage;
    payment.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
    payment.paidAt = paidAt;
    payment.validate();
    return payment;
  }

  public void markPaid(String referenceType, long referenceId) {
    require(PaymentStatus.PAID);
    validateReference(referenceType, referenceId);
    this.status = PaymentStatus.PAID;
    this.referenceType = referenceType;
    this.referenceId = referenceId;
    this.paidAt = Instant.now();
    this.updatedAt = this.paidAt;
    validate();
  }

  public void attachReference(String referenceType, long referenceId) {
    if (status != PaymentStatus.PAID) {
      throw new IllegalStateException("cannot attach a reference to a " + status + " payment");
    }
    validateReference(referenceType, referenceId);
    this.referenceType = referenceType;
    this.referenceId = referenceId;
    this.updatedAt = Instant.now();
    validate();
  }

  public void markFailed(PaymentError reason, String message) {
    require(PaymentStatus.FAILED);
    if (reason == null) throw new IllegalArgumentException("reason is required");
    this.status = PaymentStatus.FAILED;
    this.failureReason = reason;
    this.failureMessage = message;
    this.updatedAt = Instant.now();
    validate();
  }

  private static void validateReference(String referenceType, long referenceId) {
    if (referenceType == null || referenceType.isBlank()) {
      throw new IllegalArgumentException("referenceType is required");
    }
    if (referenceId < 0) {
      throw new IllegalArgumentException("referenceId must be non-negative");
    }
    if (referenceId == 0 && !"NONE".equals(referenceType)) {
      throw new IllegalArgumentException("referenceId 0 is only allowed with referenceType NONE");
    }
  }

  private void require(PaymentStatus target) {
    if (!status.canTransitionTo(target)) {
      throw new IllegalStateException("cannot transition from " + status + " to " + target);
    }
  }

  private void validate() {
    if (id < 0) throw new IllegalStateException("Payment id cannot be negative");
    if (payerType == null || payerType.isBlank()) throw new IllegalStateException("Missing payer type");
    if (payerId <= 0) throw new IllegalStateException("Persisted payment must have a payer");
    if (!Double.isFinite(amount) || amount <= 0) {
      throw new IllegalStateException("Persisted payment must have a positive amount");
    }
    if (!Double.isFinite(fee) || fee < 0) {
      throw new IllegalStateException("Persisted payment cannot have a negative fee");
    }
    if (currency == null || currency.isBlank()) throw new IllegalStateException("Missing currency");
    if (paymentMethod == null) throw new IllegalStateException("Missing payment method");
    if (status != PaymentStatus.FAILED && failureReason != null) {
      throw new IllegalStateException("Only FAILED payments carry a failure reason");
    }
    status.validate(this);
  }

  public long getId() { return id; }
  public void setId(long id) {
    if (id <= 0) throw new IllegalArgumentException("id must be positive");
    this.id = id;
  }
  public String getPayerType() { return payerType; }
  public long getPayerId() { return payerId; }
  public double getAmount() { return amount; }
  public double getFee() { return fee; }
  public String getCurrency() { return currency; }
  public PaymentMethod getPaymentMethod() { return paymentMethod; }
  public PaymentStatus getStatus() { return status; }
  public String getReferenceType() { return referenceType; }
  public Long getReferenceId() { return referenceId; }
  public PaymentError getFailureReason() { return failureReason; }
  public String getFailureMessage() { return failureMessage; }
  public String getNotes() { return notes; }
  public void setNotes(String notes) { this.notes = notes; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getUpdatedAt() { return updatedAt; }
  public Instant getPaidAt() { return paidAt; }

  public boolean isPaid() { return status == PaymentStatus.PAID; }
}
