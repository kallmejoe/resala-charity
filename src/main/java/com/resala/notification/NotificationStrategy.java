package com.resala.notification;

/** STRATEGY (like Head First's FlyBehavior): one way of delivering a message. */
public interface NotificationStrategy {

    void send(String to, String message);

    /** Channel name saved with each message: EMAIL, SMS or SOCIAL. */
    String getName();
}
