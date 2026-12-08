package com.resala.notification;

/** A message sent to a user; also what the user sees in their inbox. */
public record Message(long id, long userId, String channel, String text, String sentAt) {
}
