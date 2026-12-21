package com.resala.event;

public class OpenState implements EventState {

    private final Event event;

    public OpenState(Event event) {
        this.event = event;
    }

    @Override
    public void open() {
        throw new IllegalStateException("The event is already open.");
    }

    @Override
    public void start() {
        event.setState(event.getOngoingState());
    }

    @Override
    public void complete() {
        throw new IllegalStateException("Start the event before completing it.");
    }

    @Override
    public void register(long userId) {
        // allowed: registration is open (EventService checks capacity)
    }

    @Override
    public String getName() {
        return Event.OPEN;
    }
}
