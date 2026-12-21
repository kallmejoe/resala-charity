package com.resala.event;

// observer pattern: gets told when an event changes
public interface EventObserver {

    void update(Event event, String msg);
}
