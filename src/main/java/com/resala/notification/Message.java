package com.resala.notification;

// a message in the user's inbox
public record Message(long id, long userId, String channel, String text, String sentAt) {
}
