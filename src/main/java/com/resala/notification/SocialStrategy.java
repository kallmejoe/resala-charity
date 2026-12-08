package com.resala.notification;

/** Simulated SOCIAL channel: prints instead of calling a real SOCIAL service. */
public class SocialStrategy implements NotificationStrategy {

    @Override
    public void send(String to, String message) {
        System.out.println("[SOCIAL] Social post for " + to + ": " + message);
    }

    @Override
    public String getName() {
        return "SOCIAL";
    }
}
