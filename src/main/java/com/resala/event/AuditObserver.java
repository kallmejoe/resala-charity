package com.resala.event;

import com.resala.core.Db;

import java.sql.Connection;

/** Concrete observer: writes every event change into the audit log. */
public class AuditObserver implements EventObserver {

    private final EventSubject subject;
    private final Connection conn;

    public AuditObserver(EventSubject subject, Connection conn) {
        this.subject = subject;
        this.conn = conn;
        subject.registerObserver(this);
    }

    @Override
    public void update(Event event, String msg) {
        Db.insert(conn, "INSERT INTO audit_log (action) VALUES (?)",
            "Event #" + event.getId() + " '" + event.getTitle() + "': " + msg);
    }

    public EventSubject getSubject() {
        return subject;
    }
}
