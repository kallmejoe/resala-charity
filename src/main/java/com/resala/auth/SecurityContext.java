package com.resala.auth;

public class SecurityContext {

    private static SecurityContext instance;
    private User currentUser;

    private SecurityContext() {}

    public static synchronized SecurityContext getInstance() {
        if (instance == null) {
            instance = new SecurityContext();
        }
        return instance;
    }

    public synchronized User getCurrentUser() {
        return currentUser;
    }

    public synchronized void setCurrentUser(User user) {
        this.currentUser = user;
    }

    public synchronized void clear() {
        this.currentUser = null;
    }

    public synchronized boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    public synchronized boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    public synchronized boolean isUser() {
        return hasRole(Role.USER);
    }

    public synchronized boolean isAuthenticated() {
        return currentUser != null;
    }

    public synchronized void requireAuthenticated() {
        if (currentUser == null) {
            throw new AuthException(AuthError.ACCESS_DENIED, "Authentication required.");
        }
    }

    public synchronized void requireAdmin() {
        if (!isAdmin()) {
            throw new AuthException(AuthError.ACCESS_DENIED, "Admin privileges required.");
        }
    }
}
