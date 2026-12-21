package com.resala.event;

import java.time.LocalDate;

// what the admin typed in the event form
public record EventRequest(String title, LocalDate date, String location, int capacity, long typeId) {
}
