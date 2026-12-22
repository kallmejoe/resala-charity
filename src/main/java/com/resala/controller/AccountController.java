package com.resala.controller;

import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.notification.Notifier;

import java.util.List;
import java.util.Map;

// mvc controller: log in, log out, sign up and the inbox
public class AccountController implements Controller {

    public static final List<String> ACTIONS = List.of("login", "logout", "register", "currentUser", "inbox");
    public static final List<String> NO_LOGIN_NEEDED = List.of("login", "logout", "register", "currentUser");

    private final AuthService auth;
    private final Notifier notifier;
    private final ModelSubject model;

    public AccountController(AuthService auth, Notifier notifier, ModelSubject model) {
        this.auth = auth;
        this.notifier = notifier;
        this.model = model;
    }

    @Override
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "login":
                User user = auth.login(Input.str(in, "username"), Input.str(in, "password"));
                model.notifyObservers();
                return user;
            case "logout":
                auth.logout();
                return null;
            case "register":
                return register(Input.str(in, "username"), Input.str(in, "email"), Input.str(in, "password"));
            case "currentUser":
                return auth.getSession().getCurrentUser();
            case "inbox":
                return notifier.inbox(auth.getSession().getCurrentUser().getId());
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    // the email is optional
    private User register(String username, String email, String password) {
        if (email == null || email.isBlank()) {
            return auth.register(username, password);
        }
        return auth.register(username, email, password, Role.USER);
    }
}
