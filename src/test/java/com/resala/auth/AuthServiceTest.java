package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.resala.core.Db;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private Connection conn;
    private AuthService authService;
    private SessionManager session;

    @BeforeEach
    void setUp() throws Exception {
        session = new SessionManager();
        conn = DriverManager.getConnection("jdbc:sqlite::memory:");
        runSchema(conn);
        authService = new AuthService(conn, session);
    }

    @AfterEach
    void tearDown() throws Exception {
        session = new SessionManager();
        if (conn != null && !conn.isClosed()) {
            conn.close();
        }
    }

    @Test
    void seededAdminCanLoginAndLogout() {
        User admin = authService.login("admin", "admin");

        assertEquals("admin", admin.getUsername());
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(admin.isActive());
        assertTrue(authService.getSession().isAuthenticated());
        assertTrue(session.isAdmin());

        authService.logout();

        assertFalse(authService.getSession().isAuthenticated());
        assertNull(session.getCurrentUser());
    }

    @Test
    void loginRejectsWrongPasswordAndUnknownUser() {
        assertThrows(IllegalStateException.class,
            () -> authService.login("admin", "wrong"));

        assertThrows(IllegalStateException.class,
            () -> authService.login("nobody", "pass"));
        assertFalse(authService.getSession().isAuthenticated());
    }

    @Test
    void loginRejectsInactiveAccount() {
        User alice = authService.register("alice", "alice@resala.local", "secret123", Role.USER);
        Db.update(conn, "UPDATE users SET active = 0 WHERE id = ?", alice.getId());

        assertThrows(IllegalStateException.class,
            () -> authService.login("alice", "secret123"));
        assertFalse(authService.getSession().isAuthenticated());
    }

    @Test
    void registerSuccessAndUniquenessChecks() {
        User created = authService.register("bob", "bob@resala.local", "pass123", Role.USER);

        assertTrue(created.getId() > 0);
        assertEquals("bob", created.getUsername());
        assertEquals("bob@resala.local", created.getEmail());
        assertEquals(Role.USER, created.getRole());
        assertTrue(created.isActive());
        assertNotNull(created.getCreatedAt());

        Optional<User> found = authService.findByUsername("bob");
        assertTrue(found.isPresent());
        assertEquals(created.getId(), found.get().getId());

        assertThrows(IllegalStateException.class,
            () -> authService.register("bob", "other@resala.local", "pass123", Role.USER));
        assertThrows(IllegalStateException.class, () -> authService.register("BOB", "bob2@resala.local", "pass123", Role.USER));

        assertThrows(IllegalStateException.class,
            () -> authService.register("charlie", "BOB@resala.local", "pass123", Role.USER));
    }

    @Test
    void passwordIsStoredHashed() {
        User alice = authService.register("alice", "alice@resala.local", "secret123", Role.USER);
        assertFalse(alice.getPasswordHash().contains("secret123"));
    }

    @Test
    void loginIgnoresTheCaseOfTheUsername() {
        authService.register("Alice", "alice@resala.local", "secret123", Role.USER);
        assertEquals("Alice", authService.login("Alice", "secret123").getUsername());
        authService.logout();
        assertEquals("Alice", authService.login("alice", "secret123").getUsername());
    }

    private void runSchema(Connection conn) throws Exception {
        String script;
        try (InputStream in = getClass().getResourceAsStream("/schema.sql")) {
            assertNotNull(in, "/schema.sql not found on classpath");
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (String sql : script.replaceAll("(?m)--.*$", "").split(";")) {
            if (sql.isBlank()) continue;
            try (Statement st = conn.createStatement()) {
                st.execute(sql.trim());
            }
        }
    }
}
