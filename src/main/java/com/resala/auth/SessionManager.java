package com.resala.auth;

// remembers who is logged in
public class SessionManager {

    private User currentUser;

    public void start(User user) {
        this.currentUser = user;
    }

    public void end() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    public boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    public boolean isAuthenticated() {
        return currentUser != null;
    }

    // the protection proxies call these before the real controllers
    public void requireLogin() {
        if (!isAuthenticated()) {
            throw new IllegalStateException("Please log in first.");
        }
    }

    public void requireAdmin() {
        requireLogin();
        if (!isAdmin()) {
            throw new IllegalStateException("Only an admin can do this.");
        }
    }
}
