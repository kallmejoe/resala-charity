package com.resala.event;

/** OBSERVER (like Head First's Observer): told whenever an event changes. */
public interface EventObserver {

    void update(Event event, String msg);
}
