package com.resala.admin;

// one row of the event types table
public record EventType(long id, String name) {
    @Override
    public String toString() {
        return name;
    }
}
