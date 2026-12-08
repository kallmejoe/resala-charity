package com.resala.event;

/** A user's (free) registration for an event, with its ticket code. */
public record EventRegistration(long id, long eventId, long userId, String ticketCode, boolean attended) {
}
