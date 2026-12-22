package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionManagerTest {

    private SessionManager session = new SessionManager();

    @BeforeEach
    @AfterEach
    void resetContext() {
        session = new SessionManager();
    }

    @Test
    void startsUnauthenticated() {
        SessionManager ctx = session;
        assertNull(ctx.getCurrentUser());
        assertFalse(ctx.isAuthenticated());
        assertFalse(ctx.isAdmin());
        assertFalse(ctx.hasRole(Role.USER));
        assertFalse(ctx.hasRole(Role.ADMIN));
    }

    @Test
    void tracksAdminUserAndClearsOnLogout() {
        SessionManager ctx = session;
        User admin = new User(1L, "admin", "admin@resala.local", "admin", Role.ADMIN, true, "2026-01-01");

        ctx.start(admin);

        assertSame(admin, ctx.getCurrentUser());
        assertTrue(ctx.isAuthenticated());
        assertTrue(ctx.isAdmin());
        assertFalse(ctx.hasRole(Role.USER));
        assertTrue(ctx.hasRole(Role.ADMIN));

        ctx.end();

        assertNull(ctx.getCurrentUser());
        assertFalse(ctx.isAuthenticated());
        assertFalse(ctx.isAdmin());
    }

    @Test
    void tracksStandardUserRole() {
        SessionManager ctx = session;
        User user = new User(2L, "alice", "alice@resala.local", "pass", Role.USER, true, "2026-01-01");

        ctx.start(user);

        assertTrue(ctx.isAuthenticated());
        assertTrue(ctx.hasRole(Role.USER));
        assertFalse(ctx.isAdmin());
        assertTrue(ctx.hasRole(Role.USER));
    }
}
