package com.resala.auth;

/** Remembers who is logged in, so the menu, the proxy and "my ..." screens know the current user. */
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

    public boolean isUser() {
        return hasRole(Role.USER);
    }

    public boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    public boolean isAuthenticated() {
        return currentUser != null;
    }

    public void requireAuthenticated() {
        if (currentUser == null) {
            throw new AuthException(AuthError.ACCESS_DENIED, "Please log in first.");
        }
    }
}
