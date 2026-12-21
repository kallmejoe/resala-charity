package com.resala.event;

import com.resala.core.Db;
import com.resala.notification.Notifier;

import java.sql.Connection;
import java.util.List;

/** Concrete observer: messages every registered attendee (CR4) through the Notifier. */
public class AttendeeNotificationObserver implements EventObserver {

    private final EventSubject subject;
    private final Notifier notifier;
    private final Connection conn;

    public AttendeeNotificationObserver(EventSubject subject, Notifier notifier, Connection conn) {
        this.subject = subject;
        this.notifier = notifier;
        this.conn = conn;
        subject.registerObserver(this);
    }

    @Override
    public void update(Event event, String msg) {
        List<Long> attendees = Db.list(conn, "SELECT user_id FROM event_registrations WHERE event_id = ?",
            rs -> rs.getLong(1), event.getId());
        for (long userId : attendees) {
            notifier.send(userId, "[" + event.getTitle() + "] " + msg);
        }
    }

    public EventSubject getSubject() {
        return subject;
    }
}
