package com.resala.notification;

/** Simulated EMAIL channel: prints instead of calling a real EMAIL service. */
public class EmailStrategy implements NotificationStrategy {

    @Override
    public void send(String to, String message) {
        System.out.println("[EMAIL] Email to " + to + ": " + message);
    }

    @Override
    public String getName() {
        return "EMAIL";
    }
}
