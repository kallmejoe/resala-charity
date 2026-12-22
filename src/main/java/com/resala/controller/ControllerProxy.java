package com.resala.controller;

import com.resala.auth.SessionManager;

import java.util.List;
import java.util.Map;

// proxy pattern: checks who is logged in, then calls the real controller
public class ControllerProxy implements Controller {

    private final Controller real;
    private final SessionManager session;
    private final List<String> adminOnly;
    private final List<String> noLoginNeeded;

    public ControllerProxy(Controller real, SessionManager session, List<String> adminOnly, List<String> noLoginNeeded) {
        this.real = real;
        this.session = session;
        this.adminOnly = adminOnly;
        this.noLoginNeeded = noLoginNeeded;
    }

    @Override
    public Object handle(String action, Map<String, Object> input) {
        if (!noLoginNeeded.contains(action) && session.getCurrentUser() == null) {
            throw new IllegalStateException("Please log in first.");
        }
        if (adminOnly.contains(action) && !session.isAdmin()) {
            throw new IllegalStateException("Only an admin can do this.");
        }
        return real.handle(action, input);
    }
}
