package com.resala.notification;

// fake social media post, just prints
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
