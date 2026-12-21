package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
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
        assertTrue(authService.isAuthenticated());
        assertTrue(session.isAdmin());

        authService.logout();

        assertFalse(authService.isAuthenticated());
        assertNull(session.getCurrentUser());
    }

    @Test
    void loginRejectsWrongPasswordAndUnknownUser() {
        AuthException badPass = assertThrows(AuthException.class,
            () -> authService.login("admin", "wrong"));
        assertEquals(AuthError.INVALID_CREDENTIALS, badPass.error());

        AuthException unknown = assertThrows(AuthException.class,
            () -> authService.login("nobody", "pass"));
        assertEquals(AuthError.INVALID_CREDENTIALS, unknown.error());
        assertFalse(authService.isAuthenticated());
    }

    @Test
    void loginRejectsInactiveAccount() {
        User alice = authService.register("alice", "alice@resala.local", "secret123", Role.USER);
        authService.setUserActive(alice.getId(), false);

        AuthException ex = assertThrows(AuthException.class,
            () -> authService.login("alice", "secret123"));
        assertEquals(AuthError.ACCOUNT_INACTIVE, ex.error());
        assertFalse(authService.isAuthenticated());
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

        AuthException dupUser = assertThrows(AuthException.class,
            () -> authService.register("bob", "other@resala.local", "pass123", Role.USER));
        assertEquals(AuthError.USERNAME_TAKEN, dupUser.error());
        assertThrows(AuthException.class, () -> authService.register("BOB", "bob2@resala.local", "pass123", Role.USER));

        AuthException dupEmail = assertThrows(AuthException.class,
            () -> authService.register("charlie", "BOB@resala.local", "pass123", Role.USER));
        assertEquals(AuthError.EMAIL_TAKEN, dupEmail.error());
    }

    @Test
    void changePasswordVerifiesOldAndUpdatesHash() {
        User alice = authService.register("alice", "alice@resala.local", "oldpass", Role.USER);

        AuthException badOld = assertThrows(AuthException.class,
            () -> authService.changePassword(alice.getId(), "wrong", "newpass"));
        assertEquals(AuthError.INVALID_CREDENTIALS, badOld.error());

        authService.changePassword(alice.getId(), "oldpass", "newpass");

        assertThrows(AuthException.class, () -> authService.login("alice", "oldpass"));
        User loggedIn = authService.login("alice", "newpass");
        assertEquals("alice", loggedIn.getUsername());
    }

    @Test
    void adminHelpersListAndUpdateRole() {
        User alice = authService.register("alice", "alice@resala.local", "secret", Role.USER);
        authService.updateUserRole(alice.getId(), Role.ADMIN);

        List<User> all = authService.listUsers();
        assertTrue(all.size() >= 2);
        User reloaded = authService.findById(alice.getId()).orElseThrow();
        assertEquals(Role.ADMIN, reloaded.getRole());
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
