package com.resala.controller;

import com.resala.admin.ActivityLog;
import com.resala.auth.Role;
import com.resala.auth.SessionManager;
import com.resala.auth.User;

import java.util.List;

// protection proxy: checks who is logged in, then calls the real controller
public class AdminControllerProxy implements AdminActions {

    private final AdminActions real;
    private final SessionManager session;

    public AdminControllerProxy(AdminActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public List<User> users() {
        session.requireAdmin();
        return real.users();
    }

    @Override
    public void changeRole(User user, Role role) {
        session.requireAdmin();
        real.changeRole(user, role);
    }

    @Override
    public void setActive(User user, boolean active) {
        session.requireAdmin();
        real.setActive(user, active);
    }

    @Override
    public List<Object> lookups(String table) {
        session.requireAdmin();
        return real.lookups(table);
    }

    @Override
    public void addLookup(String table, String name) {
        session.requireAdmin();
        real.addLookup(table, name);
    }

    @Override
    public void updateLookup(String table, long id, String name) {
        session.requireAdmin();
        real.updateLookup(table, id, name);
    }

    @Override
    public void deleteLookup(String table, long id) {
        session.requireAdmin();
        real.deleteLookup(table, id);
    }

    @Override
    public List<ActivityLog> activityLog() {
        session.requireAdmin();
        return real.activityLog();
    }

    @Override
    public void sendMessage(long userId, String text) {
        session.requireAdmin();
        real.sendMessage(userId, text);
    }

    @Override
    public void setChannel(String name) {
        session.requireAdmin();
        real.setChannel(name);
    }

    @Override
    public String channel() {
        session.requireLogin();
        return real.channel();
    }

    @Override
    public boolean emailConfigured() {
        session.requireLogin();
        return real.emailConfigured();
    }

    @Override
    public String lastEmailStatus() {
        session.requireLogin();
        return real.lastEmailStatus();
    }
}
