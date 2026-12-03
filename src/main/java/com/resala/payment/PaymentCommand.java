package com.resala.payment;

public record PaymentCommand(
    double amount,
    String currency,
    PaymentMethod paymentMethod,
    String token,
    String description
) {}
