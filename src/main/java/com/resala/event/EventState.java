package com.resala.event;

// state pattern: each state allows or refuses these actions
public interface EventState {

    void open();

    void start();

    void complete();

    void register(long userId);

    String getName();
}
