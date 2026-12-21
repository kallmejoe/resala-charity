package com.resala.event;

import java.time.LocalDate;

/** The "data" typed in to create or edit an event (helper DTO, not drawn in the diagram). */
public record EventRequest(String title, LocalDate date, String location, int capacity, long typeId) {
}
