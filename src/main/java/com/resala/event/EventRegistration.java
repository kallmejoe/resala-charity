package com.resala.event;

// a user's ticket for an event
public record EventRegistration(long id, long eventId, long userId, String ticketCode, boolean attended) {
}
