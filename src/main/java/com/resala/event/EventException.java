package com.resala.event;

/** Thrown when an action is not allowed for an event in its current state. */
public class EventException extends IllegalStateException {
    public EventException(String message) {
        super(message);
    }
}
