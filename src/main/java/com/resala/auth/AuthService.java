package com.resala.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AuthService {

    private final Connection conn;
    private final PasswordHasher hasher;
    private final SessionManager session;

    public AuthService(Connection conn, SessionManager session) {
        this(conn, session, new SimplePasswordHasher());
    }

    public AuthService(Connection conn, SessionManager session, PasswordHasher hasher) {
        if (conn == null) {
            throw new IllegalArgumentException("Database connection is required");
        }
        if (session == null) {
            throw new IllegalArgumentException("SessionManager is required");
        }
        if (hasher == null) {
            throw new IllegalArgumentException("PasswordHasher is required");
        }
        this.conn = conn;
        this.session = session;
        this.hasher = hasher;
    }

    public SessionManager getSession() {
        return session;
    }

    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new AuthException(AuthError.INVALID_CREDENTIALS, "Username and password are required.");
        }

        User user = findByUsername(username.trim())
            .orElseThrow(() -> new AuthException(AuthError.INVALID_CREDENTIALS, "Invalid username or password."));

        if (!user.isActive()) {
            throw new AuthException(AuthError.ACCOUNT_INACTIVE, "This account has been disabled.");
        }

        if (!hasher.verify(password, user.getPasswordHash())) {
            throw new AuthException(AuthError.INVALID_CREDENTIALS, "Invalid username or password.");
        }

        session.start(user);
        return user;
    }

    /** Self-registration from the login screen: a normal USER account. */
    public User register(String username, String password) {
        String clean = requireNonBlank(username, "Username");
        return register(clean, clean.toLowerCase() + "@resala.local", password, Role.USER);
    }

    public User register(String username, String email, String password, Role role) {
        String cleanUsername = requireNonBlank(username, "Username");
        String cleanEmail = requireNonBlank(email, "Email");
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required.");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required.");
        }

        if (existsByUsername(cleanUsername)) {
            throw new AuthException(AuthError.USERNAME_TAKEN, "Username '" + cleanUsername + "' is already taken.");
        }
        if (existsByEmail(cleanEmail)) {
            throw new AuthException(AuthError.EMAIL_TAKEN, "Email '" + cleanEmail + "' is already registered.");
        }

        String hashed = hasher.hash(password);
        String sql = "INSERT INTO users (username, email, password_hash, role, active) VALUES (?, ?, ?, ?, 1)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cleanUsername);
            ps.setString(2, cleanEmail);
            ps.setString(3, hashed);
            ps.setString(4, role.name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    return findById(id).orElseThrow(
                        () -> new IllegalStateException("Failed to load newly created user #" + id)
                    );
                }
            }
            throw new IllegalStateException("No generated key returned when creating user.");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to register user: " + e.getMessage(), e);
        }
    }

    public void changePassword(long userId, String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException("New password is required.");
        }

        User user = findById(userId)
            .orElseThrow(() -> new AuthException(AuthError.USER_NOT_FOUND, "User not found."));

        if (!hasher.verify(oldPassword, user.getPasswordHash())) {
            throw new AuthException(AuthError.INVALID_CREDENTIALS, "Current password is incorrect.");
        }

        String newHash = hasher.hash(newPassword);
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to change password: " + e.getMessage(), e);
        }

        User current = session.getCurrentUser();
        if (current != null && current.getId() == userId) {
            current.setPasswordHash(newHash);
        }
    }

    public void logout() {
        session.end();
    }

    public Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT id, username, email, password_hash, role, active, created_at FROM users WHERE LOWER(username) = LOWER(?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find user by username: " + e.getMessage(), e);
        }
    }

    public Optional<User> findById(long id) {
        String sql = "SELECT id, username, email, password_hash, role, active, created_at FROM users WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find user by id: " + e.getMessage(), e);
        }
    }

    public List<User> listUsers() {
        String sql = "SELECT id, username, email, password_hash, role, active, created_at FROM users ORDER BY id ASC";
        List<User> users = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(mapRow(rs));
            }
            return users;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list users: " + e.getMessage(), e);
        }
    }

    public void setUserActive(long userId, boolean active) {
        String sql = "UPDATE users SET active = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0);
            ps.setLong(2, userId);
            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new AuthException(AuthError.USER_NOT_FOUND, "User #" + userId + " not found.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update user active state: " + e.getMessage(), e);
        }
    }

    public void updateUserRole(long userId, Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Role is required.");
        }
        String sql = "UPDATE users SET role = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setLong(2, userId);
            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new AuthException(AuthError.USER_NOT_FOUND, "User #" + userId + " not found.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update user role: " + e.getMessage(), e);
        }
    }

    public boolean isAuthenticated() {
        return session.isAuthenticated();
    }

    private boolean existsByUsername(String username) {
        String sql = "SELECT 1 FROM users WHERE LOWER(username) = LOWER(?) LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check username uniqueness: " + e.getMessage(), e);
        }
    }

    private boolean existsByEmail(String email) {
        String sql = "SELECT 1 FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check email uniqueness: " + e.getMessage(), e);
        }
    }

    private static User mapRow(ResultSet rs) throws SQLException {
        return new User(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("email"),
            rs.getString("password_hash"),
            Role.valueOf(rs.getString("role")),
            rs.getInt("active") == 1,
            rs.getString("created_at")
        );
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }
}
