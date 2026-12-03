package com.resala.payment;

// This simulates payment results and does not move real money.
public class FakePaymentProvider {

  private final long latencyMillis;

  public FakePaymentProvider() {
    this(0);
  }

  public FakePaymentProvider(long latencyMillis) {
    this.latencyMillis = latencyMillis;
  }

  public String makePayment(double amount, String code, String tok) {
    if (latencyMillis > 0) {
      try {
        Thread.sleep(latencyMillis);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }

    if (!"CASH".equalsIgnoreCase(code) && (tok == null || tok.isBlank())) {
      return "05";
    }

    long minorUnits = Math.round(Math.abs(amount) * 100.0);
    int tail = (int) (minorUnits % 10);
    if (tail == 0) {
      return "51";
    }
    if (tail == 5) {
      return "TIMEOUT";
    }
    if (tail == 7) {
      return "UNAVAILABLE";
    }
    return "00";
  }
}
