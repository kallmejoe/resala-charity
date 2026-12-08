package com.resala.event;

/**
 * STATE (like Head First's GumballMachine State): every state answers the same four requests;
 * each concrete state decides what is allowed and which state comes next.
 */
public interface EventState {

    void open();

    void start();

    void complete();

    void register(long userId);

    /** The name stored in the database: PLANNED, OPEN, ONGOING or COMPLETED. */
    String getName();
}
