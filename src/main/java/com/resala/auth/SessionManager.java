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

    public boolean isUser() {
        return hasRole(Role.USER);
    }

    public boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    public boolean isAuthenticated() {
        return currentUser != null;
    }
}
