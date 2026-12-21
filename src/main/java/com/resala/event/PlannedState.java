package com.resala.event;

public class PlannedState implements EventState {

    private final Event event;

    public PlannedState(Event event) {
        this.event = event;
    }

    @Override
    public void open() {
        event.setState(event.getOpenState());
    }

    @Override
    public void start() {
        throw new IllegalStateException("Open the event for registration before starting it.");
    }

    @Override
    public void complete() {
        throw new IllegalStateException("A planned event cannot be completed before it runs.");
    }

    @Override
    public void register(long userId) {
        throw new IllegalStateException("Registration has not opened yet.");
    }

    @Override
    public String getName() {
        return Event.PLANNED;
    }
}
