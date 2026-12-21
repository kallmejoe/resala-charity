package com.resala.admin;

// one row of the need types table
public record NeedType(long id, String name) {
    @Override
    public String toString() {
        return name;
    }
}
