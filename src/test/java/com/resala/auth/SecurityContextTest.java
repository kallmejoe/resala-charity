package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SecurityContextTest {

    @BeforeEach
    @AfterEach
    void resetContext() {
        SecurityContext.getInstance().clear();
    }

    @Test
    void startsUnauthenticated() {
        SecurityContext ctx = SecurityContext.getInstance();
        assertNull(ctx.getCurrentUser());
        assertFalse(ctx.isAuthenticated());
        assertFalse(ctx.isAdmin());
        assertFalse(ctx.isUser());
        assertFalse(ctx.hasRole(Role.ADMIN));
    }

    @Test
    void tracksAdminUserAndClearsOnLogout() {
        SecurityContext ctx = SecurityContext.getInstance();
        User admin = new User(1L, "admin", "admin@resala.local", "admin", Role.ADMIN, true, "2026-01-01");

        ctx.setCurrentUser(admin);

        assertSame(admin, ctx.getCurrentUser());
        assertTrue(ctx.isAuthenticated());
        assertTrue(ctx.isAdmin());
        assertFalse(ctx.isUser());
        assertTrue(ctx.hasRole(Role.ADMIN));

        ctx.clear();

        assertNull(ctx.getCurrentUser());
        assertFalse(ctx.isAuthenticated());
        assertFalse(ctx.isAdmin());
    }

    @Test
    void tracksStandardUserRole() {
        SecurityContext ctx = SecurityContext.getInstance();
        User user = new User(2L, "alice", "alice@resala.local", "pass", Role.USER, true, "2026-01-01");

        ctx.setCurrentUser(user);

        assertTrue(ctx.isAuthenticated());
        assertTrue(ctx.isUser());
        assertFalse(ctx.isAdmin());
        assertTrue(ctx.hasRole(Role.USER));
    }
}
