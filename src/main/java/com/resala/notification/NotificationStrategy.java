package com.resala.notification;

// strategy pattern: a way to send messages
public interface NotificationStrategy {

    void send(String to, String message);

    String getName();
}
