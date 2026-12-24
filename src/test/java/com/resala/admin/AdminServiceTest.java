package com.resala.admin;

import com.resala.TestDb;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SessionManager;
import com.resala.auth.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

// lookup tables, users and the activity log
class AdminServiceTest {

    private SessionManager session;
    private AuthService auth;
    private AdminService admin;

    @BeforeEach
    void setUp() {
        Connection conn = TestDb.fresh();
        session = new SessionManager();
        auth = new AuthService(conn, session);
        admin = new AdminService(conn, session);
    }

    @Test
    void addsALookup() {
        auth.login("admin", "admin");
        admin.addLookup("skills", "Cooking");
        assertTrue(admin.listLookups("skills").toString().contains("Cooking"));
    }

    @Test
    void lookupCrudAndActivityLog() {
        auth.login("admin", "admin");
        admin.addLookup("event_types", "Blood drive");
        EventType t = (EventType) admin.listLookups("event_types").stream()
            .filter(x -> x.toString().equals("Blood drive")).findFirst().orElseThrow();
        admin.updateLookup("event_types", t.id(), "Blood donation drive");
        admin.deleteLookup("event_types", t.id());
        assertTrue(admin.listLookups("event_types").stream().noneMatch(x -> x.toString().startsWith("Blood")));
        assertEquals(3, admin.viewActivityLog().size());
        assertEquals("Deleted 'Blood donation drive' from event_types", admin.viewActivityLog().get(0).action());
        assertThrows(IllegalArgumentException.class, () -> admin.deleteLookup("event_types", t.id()));
        assertEquals(3, admin.viewActivityLog().size(), "a refused delete is not logged");
        assertThrows(IllegalArgumentException.class, () -> admin.addLookup("users", "x"));
    }

    @Test
    void manageUserChangesRoleAndActiveFlag() {
        auth.login("admin", "admin");
        User u = admin.listUsers().stream().filter(x -> x.getUsername().equals("user")).findFirst().orElseThrow();
        u.setActive(false);
        admin.manageUser(u);
        assertThrows(IllegalStateException.class, () -> auth.login("user", "user"));
        u.setActive(true);
        u.setRole(Role.ADMIN);
        admin.manageUser(u);
        assertEquals(Role.ADMIN, auth.login("user", "user").getRole());
    }

    @Test
    void adminCannotLockThemselvesOutAndTheActivityLogSaysWho() {
        User me = auth.login("admin", "admin");
        User copy = admin.listUsers().get(0);
        assertEquals(me.getId(), copy.getId());
        copy.setRole(Role.USER);
        assertThrows(IllegalStateException.class, () -> admin.manageUser(copy));

        admin.addLookup("skills", "Cooking");
        assertEquals(me.getId(), admin.viewActivityLog().get(0).userId());
    }
}
