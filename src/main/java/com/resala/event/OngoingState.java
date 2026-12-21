package com.resala.event;

public class OngoingState implements EventState {

    private final Event event;

    public OngoingState(Event event) {
        this.event = event;
    }

    @Override
    public void open() {
        throw new IllegalStateException("The event is already running.");
    }

    @Override
    public void start() {
        throw new IllegalStateException("The event is already running.");
    }

    @Override
    public void complete() {
        event.setState(event.getCompletedState());
    }

    @Override
    public void register(long userId) {
        throw new IllegalStateException("Registration closed: the event has started.");
    }

    @Override
    public String getName() {
        return Event.ONGOING;
    }
}
