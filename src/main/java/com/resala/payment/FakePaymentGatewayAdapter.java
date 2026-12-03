package com.resala.payment;

import java.util.List;
import java.util.Objects;

public class FakePaymentGatewayAdapter implements PaymentGateway {

  private final FakePaymentProvider provider;
  private final List<PaymentMethod> methods;

  public FakePaymentGatewayAdapter(FakePaymentProvider provider) {
    this(provider, List.of(
        new CashPaymentMethod(),
        new CardPaymentMethod(),
        new WalletPaymentMethod()));
  }

  public FakePaymentGatewayAdapter(FakePaymentProvider provider, List<PaymentMethod> methods) {
    this.provider = Objects.requireNonNull(provider, "provider is required");
    this.methods = List.copyOf(Objects.requireNonNull(methods, "methods is required"));
  }

  @Override
  public List<PaymentMethod> getAvailableMethods() {
    return methods;
  }

  @Override
  public GatewayResult charge(PaymentCommand cmd) {
    String status = provider.makePayment(cmd.amount(), cmd.paymentMethod().code(), cmd.token());
    return switch (status) {
      case "00" -> GatewayResult.approved(cmd.amount(), cmd.currency(), "Approved");
      case "51", "54" -> GatewayResult.failed(
          PaymentError.PROVIDER_DECLINED, "Insufficient funds", cmd.amount(), cmd.currency());
      case "05" -> GatewayResult.failed(
          PaymentError.PROVIDER_DECLINED, "Missing payment token", cmd.amount(), cmd.currency());
      case "TIMEOUT" -> GatewayResult.failed(
          PaymentError.PROVIDER_TIMEOUT, PaymentError.PROVIDER_TIMEOUT.message(), cmd.amount(), cmd.currency());
      case "UNAVAILABLE" -> GatewayResult.failed(
          PaymentError.PROVIDER_UNAVAILABLE, PaymentError.PROVIDER_UNAVAILABLE.message(), cmd.amount(), cmd.currency());
      default -> GatewayResult.failed(
          PaymentError.PROVIDER_UNAVAILABLE, "Unexpected provider response: " + status, cmd.amount(), cmd.currency());
    };
  }
}
