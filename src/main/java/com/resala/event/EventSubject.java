package com.resala.event;

/** OBSERVER subject (like Head First's Subject): observers register here to hear about event changes. */
public interface EventSubject {

    void registerObserver(EventObserver o);

    void removeObserver(EventObserver o);

    void notifyObservers(Event event, String msg);
}
