package com.resala.event;

// observer pattern: observers register here
public interface EventSubject {

    void registerObserver(EventObserver o);

    void removeObserver(EventObserver o);

    void notifyObservers(Event event, String msg);
}
