package com.resala.notification;

import com.resala.core.Db;

import java.sql.Connection;
import java.util.List;

/**
 * STRATEGY context (like Head First's Duck): holds the current channel and delegates sending to it.
 * The channel can be switched at runtime with setStrategy(). Every message is also saved to the
 * user's inbox.
 */
public class Notifier {

    private NotificationStrategy strategy;
    private final Connection conn;

    public Notifier(Connection conn, NotificationStrategy strategy) {
        this.conn = conn;
        this.strategy = strategy;
    }

    public void setStrategy(NotificationStrategy s) {
        this.strategy = s;
    }

    public NotificationStrategy getStrategy() {
        return strategy;
    }

    /** Sends a message to a user through the current channel and saves it in their inbox. */
    public void send(long userId, String text) {
        strategy.send(addressFor(userId), text);
        Db.insert(conn, "INSERT INTO messages (user_id, channel, text) VALUES (?, ?, ?)",
            userId, strategy.getName(), text);
    }

    /** Email for the EMAIL channel, a phone number for SMS (from the volunteer or donor profile), the username otherwise. */
    private String addressFor(long userId) {
        String address;
        if (strategy.getName().equals("EMAIL")) {
            address = Db.one(conn, "SELECT email FROM users WHERE id = ?", rs -> rs.getString(1), userId).orElse(null);
        } else if (strategy.getName().equals("SMS")) {
            address = Db.one(conn, "SELECT phone FROM volunteers WHERE user_id = ? AND phone <> '' "
                + "UNION ALL SELECT phone FROM donors WHERE user_id = ? AND phone <> ''", rs -> rs.getString(1), userId, userId)
                .orElse(null);
        } else {
            address = Db.one(conn, "SELECT username FROM users WHERE id = ?", rs -> rs.getString(1), userId).orElse(null);
        }
        if (address == null) {
            return "user #" + userId;
        }
        return address;
    }

    /** For people without a login (e.g. a walk-in donor): send only, there is no inbox to save to. */
    public void sendToAddress(String address, String text) {
        strategy.send(address, text);
    }

    public List<Message> inbox(long userId) {
        return Db.list(conn, "SELECT id, user_id, channel, text, sent_at FROM messages WHERE user_id = ? ORDER BY id DESC",
            rs -> new Message(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5)),
            userId);
    }
}
