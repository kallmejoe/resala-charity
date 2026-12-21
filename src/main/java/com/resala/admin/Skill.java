package com.resala.admin;

// one row of the skills table
public record Skill(long id, String name) {
    @Override
    public String toString() {
        return name;
    }
}
