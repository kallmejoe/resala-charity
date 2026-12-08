package com.resala.auth;

/** Remembers who is logged in, so the menu, the proxy and "my ..." screens know the current user. */
public class SessionManager {

    private User currentUser;

    public synchronized void start(User user) {
        this.currentUser = user;
    }

    public synchronized void end() {
        this.currentUser = null;
    }

    public synchronized User getCurrentUser() {
        return currentUser;
    }

    public synchronized boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    public synchronized boolean isUser() {
        return hasRole(Role.USER);
    }

    public synchronized boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    public synchronized boolean isAuthenticated() {
        return currentUser != null;
    }

    public synchronized void requireAuthenticated() {
        if (currentUser == null) {
            throw new AuthException(AuthError.ACCESS_DENIED, "Please log in first.");
        }
    }
}
