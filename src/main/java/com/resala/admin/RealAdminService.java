package com.resala.admin;

import com.resala.auth.User;
import com.resala.core.Db;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** PROXY real subject: does the actual admin work (users, lookup tables, audit log). No access checks here. */
public class RealAdminService implements AdminService {

    private static final Map<String, String> TABLES = Map.of(
        "event_types", "event_types", "eventtype", "event_types",
        "skills", "skills", "skill", "skills",
        "need_types", "need_types", "needtype", "need_types");

    private final Connection conn;

    public RealAdminService(Connection conn) {
        this.conn = conn;
    }

    /** Saves an admin's edit of a user: email, role and whether the account is active. */
    @Override
    public void manageUser(User user) {
        if (Db.update(conn, "UPDATE users SET email = ?, role = ?, active = ? WHERE id = ?",
                user.getEmail(), user.getRole().name(), user.isActive(), user.getId()) == 0) {
            throw new IllegalArgumentException("User #" + user.getId() + " not found.");
        }
        log("User '" + user.getUsername() + "' updated: role " + user.getRole() + (user.isActive() ? "" : ", disabled"));
    }

    @Override
    public List<User> listUsers() {
        return Db.list(conn, "SELECT id, username, email, password_hash, role, active, created_at FROM users ORDER BY id",
            rs -> new User(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                com.resala.auth.Role.valueOf(rs.getString(5)), rs.getInt(6) == 1, rs.getString(7)));
    }

    @Override
    public List<?> listLookups(String table) {
        String t = table(table);
        return Db.list(conn, "SELECT id, name FROM " + t + " ORDER BY name", rs -> switch (t) {
            case "skills" -> new Skill(rs.getLong(1), rs.getString(2));
            case "need_types" -> new NeedType(rs.getLong(1), rs.getString(2));
            default -> new EventType(rs.getLong(1), rs.getString(2));
        });
    }

    @Override
    public void addLookup(String table, String name) {
        Db.insert(conn, "INSERT INTO " + table(table) + " (name) VALUES (?)", clean(name));
        log("Added '" + clean(name) + "' to " + table(table));
    }

    @Override
    public void updateLookup(String table, long id, String name) {
        if (Db.update(conn, "UPDATE " + table(table) + " SET name = ? WHERE id = ?", clean(name), id) == 0) {
            throw new IllegalArgumentException("Row #" + id + " not found in " + table(table) + ".");
        }
        log("Renamed " + table(table) + " #" + id + " to '" + clean(name) + "'");
    }

    @Override
    public void deleteLookup(String table, long id) {
        Db.update(conn, "DELETE FROM " + table(table) + " WHERE id = ?", id);
        log("Deleted " + table(table) + " #" + id);
    }

    @Override
    public List<AuditLog> viewAuditLog() {
        return Db.list(conn, "SELECT id, COALESCE(user_id, 0), action, time FROM audit_log ORDER BY id DESC",
            rs -> new AuditLog(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4)));
    }

    private void log(String action) {
        Db.insert(conn, "INSERT INTO audit_log (action) VALUES (?)", action);
    }

    private static String table(String name) {
        String t = TABLES.get(name == null ? "" : name.toLowerCase().replace(" ", ""));
        if (t == null) {
            throw new IllegalArgumentException("Unknown lookup table: " + name);
        }
        return t;
    }

    private static String clean(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required.");
        }
        return name.trim();
    }
}
