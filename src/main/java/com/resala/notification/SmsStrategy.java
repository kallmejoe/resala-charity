package com.resala.notification;

// fake sms, just prints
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
