package com.resala.event;

public class CompletedState implements EventState {

    private final Event event;

    public CompletedState(Event event) {
        this.event = event;
    }

    @Override
    public void open() {
        throw new EventException("The event is over.");
    }

    @Override
    public void start() {
        throw new EventException("The event is over.");
    }

    @Override
    public void complete() {
        throw new EventException("The event is already completed.");
    }

    @Override
    public void register(long userId) {
        throw new EventException("Registration closed: the event is over.");
    }

    @Override
    public String getName() {
        return Event.COMPLETED;
    }
}
