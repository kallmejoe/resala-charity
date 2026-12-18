package com.resala.admin;

import com.resala.TestDb;
import com.resala.auth.AuthException;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SessionManager;
import com.resala.auth.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

/** PROXY: same interface as the real service, but a USER is stopped before reaching it. */
class AdminProxyTest {

    private SessionManager session;
    private AuthService auth;
    private AdminService admin;

    @BeforeEach
    void setUp() {
        Connection conn = TestDb.fresh();
        session = new SessionManager();
        auth = new AuthService(conn, session);
        admin = new AdminServiceProxy(new RealAdminService(conn, session), session);
    }

    @Test
    void userIsBlockedAdminGetsThrough() {
        auth.login("user", "user");
        assertThrows(AuthException.class, () -> admin.addLookup("skills", "Cooking"));
        assertThrows(AuthException.class, admin::viewAuditLog);

        auth.logout();
        auth.login("admin", "admin");
        admin.addLookup("skills", "Cooking");
        assertTrue(admin.listLookups("skills").stream().anyMatch(s -> s.toString().equals("Cooking")));
    }

    @Test
    void lookupCrudAndAuditLog() {
        auth.login("admin", "admin");
        admin.addLookup("event_types", "Blood drive");
        EventType t = (EventType) admin.listLookups("event_types").stream()
            .filter(x -> x.toString().equals("Blood drive")).findFirst().orElseThrow();
        admin.updateLookup("event_types", t.id(), "Blood donation drive");
        admin.deleteLookup("event_types", t.id());
        assertTrue(admin.listLookups("event_types").stream().noneMatch(x -> x.toString().startsWith("Blood")));
        assertEquals(3, admin.viewAuditLog().size());
        assertThrows(IllegalArgumentException.class, () -> admin.addLookup("users", "x"));
    }

    @Test
    void manageUserChangesRoleAndActiveFlag() {
        auth.login("admin", "admin");
        User u = admin.listUsers().stream().filter(x -> x.getUsername().equals("user")).findFirst().orElseThrow();
        u.setActive(false);
        admin.manageUser(u);
        assertThrows(AuthException.class, () -> auth.login("user", "user"));
        u.setActive(true);
        u.setRole(Role.ADMIN);
        admin.manageUser(u);
        assertEquals(Role.ADMIN, auth.login("user", "user").getRole());
    }

    @Test
    void adminCannotLockThemselvesOutAndTheAuditLogSaysWho() {
        User me = auth.login("admin", "admin");
        User copy = admin.listUsers().get(0); // a separate copy of the seeded admin (the first user)
        assertEquals(me.getId(), copy.getId());
        copy.setRole(Role.USER);
        assertThrows(IllegalStateException.class, () -> admin.manageUser(copy));

        admin.addLookup("skills", "Cooking");
        assertEquals(me.getId(), admin.viewAuditLog().get(0).userId());
    }

    @Test
    void manageUserNeedsAnEmailAndARole() {
        auth.login("admin", "admin");
        User u = findUser("user");
        String oldEmail = u.getEmail();
        u.setEmail("   ");
        assertThrows(IllegalArgumentException.class, () -> admin.manageUser(u));
        u.setEmail(oldEmail);
        u.setRole(null);
        assertThrows(IllegalArgumentException.class, () -> admin.manageUser(u));
        assertEquals(oldEmail, findUser("user").getEmail()); // nothing was saved
    }

    private User findUser(String username) {
        for (User u : admin.listUsers()) {
            if (u.getUsername().equals(username)) {
                return u;
            }
        }
        throw new AssertionError("No user " + username);
    }
}
