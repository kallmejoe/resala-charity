package com.resala.auth;

import com.resala.core.Db;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class AuthService {

    private final Connection conn;
    private final SessionManager session;
    private final PasswordHasher hasher = new PasswordHasher();

    public AuthService(Connection conn, SessionManager session) {
        this.conn = conn;
        this.session = session;
    }

    public SessionManager getSession() {
        return session;
    }

    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new IllegalStateException("Username and password are required.");
        }
        User user = findByUsername(username.trim()).orElse(null);
        if (user == null) {
            throw new IllegalStateException("Invalid username or password.");
        }
        if (!user.isActive()) {
            throw new IllegalStateException("This account has been disabled.");
        }
        if (!hasher.verify(password, user.getPasswordHash())) {
            throw new IllegalStateException("Invalid username or password.");
        }
        session.start(user);
        return user;
    }

    public User register(String username, String password) {
        String clean = required(username, "Username");
        return register(clean, clean.toLowerCase() + "@resala.local", password, Role.USER);
    }

    public User register(String username, String email, String password, Role role) {
        String cleanUsername = required(username, "Username");
        String cleanEmail = required(email, "Email");
        required(password, "Password");
        if (findByUsername(cleanUsername).isPresent()) {
            throw new IllegalStateException("Username '" + cleanUsername + "' is already taken.");
        }
        if (Db.count(conn, "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?)", cleanEmail) > 0) {
            throw new IllegalStateException("Email '" + cleanEmail + "' is already registered.");
        }
        long id = Db.insert(conn, "INSERT INTO users (username, email, password_hash, role, active) VALUES (?, ?, ?, ?, 1)",
            cleanUsername, cleanEmail, hasher.hash(password), role.name());
        return findById(id).orElseThrow();
    }

    public void logout() {
        session.end();
    }

    public boolean isAuthenticated() {
        return session.isAuthenticated();
    }

    // upper and lower case are the same username
    public Optional<User> findByUsername(String username) {
        return Db.one(conn, SELECT_USER + " WHERE LOWER(username) = LOWER(?)", this::user, username);
    }

    public Optional<User> findById(long id) {
        return Db.one(conn, SELECT_USER + " WHERE id = ?", this::user, id);
    }

    private static final String SELECT_USER =
        "SELECT id, username, email, password_hash, role, active, created_at FROM users";

    private User user(ResultSet rs) throws SQLException {
        return new User(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
            Role.valueOf(rs.getString(5)), rs.getInt(6) == 1, rs.getString(7));
    }

    private String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required.");
        }
        return value.trim();
    }
}
