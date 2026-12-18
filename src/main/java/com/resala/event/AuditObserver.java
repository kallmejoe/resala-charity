package com.resala.event;

import com.resala.auth.SessionManager;
import com.resala.auth.User;
import com.resala.core.Db;

import java.sql.Connection;

/** Concrete observer: writes every event change into the audit log. */
public class AuditObserver implements EventObserver {

    private final EventSubject subject;
    private final Connection conn;
    private final SessionManager session; // to write who made the change

    public AuditObserver(EventSubject subject, Connection conn, SessionManager session) {
        this.subject = subject;
        this.conn = conn;
        this.session = session;
        subject.registerObserver(this);
    }

    @Override
    public void update(Event event, String msg) {
        User me = session.getCurrentUser();
        Db.insert(conn, "INSERT INTO audit_log (user_id, action) VALUES (?, ?)", me == null ? null : me.getId(),
            "Event #" + event.getId() + " '" + event.getTitle() + "': " + msg);
    }

    public EventSubject getSubject() {
        return subject;
    }
}
