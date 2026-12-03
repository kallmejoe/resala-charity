package com.resala.payment;

public record PaymentOutcome(
    long paymentId,
    PaymentStatus status,
    Long referenceId,
    String message,
    PaymentError error
) {
  public boolean isPaid() { return status == PaymentStatus.PAID; }

  public static PaymentOutcome paid(Payment p) {
    String message = "Payment approved";
    if (p.getFee() > 0) {
      message += String.format(" (processing fee %.2f EGP)", p.getFee());
    }
    return new PaymentOutcome(p.getId(), PaymentStatus.PAID, p.getReferenceId(), message, null);
  }

  public static PaymentOutcome failed(Payment p) {
    return new PaymentOutcome(p.getId(), PaymentStatus.FAILED, null,
        p.getFailureMessage(), p.getFailureReason());
  }

  public static PaymentOutcome rejected(PaymentError error, String message) {
    String resolved = (message != null && !message.isBlank()) ? message : error.message();
    return new PaymentOutcome(0, null, null, resolved, error);
  }
}
