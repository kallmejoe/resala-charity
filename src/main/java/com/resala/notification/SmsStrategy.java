package com.resala.notification;

/** Simulated SMS channel: prints instead of calling a real SMS service. */
public class SmsStrategy implements NotificationStrategy {

    @Override
    public void send(String to, String message) {
        System.out.println("[SMS] SMS to " + to + ": " + message);
    }

    @Override
    public String getName() {
        return "SMS";
    }
}
