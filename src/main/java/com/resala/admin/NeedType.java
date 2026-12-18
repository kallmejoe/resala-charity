package com.resala.admin;

/** Lookup table row, managed by admins through AdminService. */
public record NeedType(long id, String name) {
    @Override
    public String toString() {
        return name;
    }
}
