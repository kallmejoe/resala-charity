package com.resala.admin;

import com.resala.auth.AuthError;
import com.resala.auth.AuthException;
import com.resala.auth.SessionManager;
import com.resala.auth.User;

import java.util.List;

/**
 * PROXY (Head First's protection proxy): same interface as the real service, but checks that the
 * logged-in user is an admin before passing each call on.
 */
public class AdminServiceProxy implements AdminService {

    private final RealAdminService real;
    private final SessionManager session;

    public AdminServiceProxy(RealAdminService real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public void manageUser(User user) {
        checkAdmin();
        real.manageUser(user);
    }

    @Override
    public List<User> listUsers() {
        checkAdmin();
        return real.listUsers();
    }

    @Override
    public List<?> listLookups(String table) {
        checkAdmin();
        return real.listLookups(table);
    }

    @Override
    public void addLookup(String table, String name) {
        checkAdmin();
        real.addLookup(table, name);
    }

    @Override
    public void updateLookup(String table, long id, String name) {
        checkAdmin();
        real.updateLookup(table, id, name);
    }

    @Override
    public void deleteLookup(String table, long id) {
        checkAdmin();
        real.deleteLookup(table, id);
    }

    @Override
    public List<AuditLog> viewAuditLog() {
        checkAdmin();
        return real.viewAuditLog();
    }

    private void checkAdmin() {
        if (!session.isAdmin()) {
            throw new AuthException(AuthError.ACCESS_DENIED, "Only an admin can do this.");
        }
    }
}
