package com.resala.controller;

import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.command.CommandManager;
import com.resala.notification.Message;
import com.resala.notification.Notifier;

import java.util.List;

// mvc controller: log in, log out, sign up and the inbox
public class AccountController implements AccountActions {

    private final AuthService auth;
    private final Notifier notifier;
    private final ModelSubject model;
    private final CommandManager volunteerCommands;
    private final CommandManager aidCommands;

    public AccountController(AuthService auth, Notifier notifier, ModelSubject model,
                             CommandManager volunteerCommands, CommandManager aidCommands) {
        this.auth = auth;
        this.notifier = notifier;
        this.model = model;
        this.volunteerCommands = volunteerCommands;
        this.aidCommands = aidCommands;
    }

    @Override
    public User login(String username, String password) {
        User user = auth.login(username, password);
        clearUndo();
        model.notifyObservers();
        return user;
    }

    @Override
    public void logout() {
        auth.logout();
        clearUndo();
    }

    // the email is optional
    @Override
    public User register(String username, String email, String password) {
        if (email == null || email.isBlank()) {
            return auth.register(username, password);
        }
        return auth.register(username, email, password, Role.USER);
    }

    @Override
    public List<Message> inbox() {
        return notifier.inbox(auth.getSession().getCurrentUser().getId());
    }

    // a new login starts with empty undo lists, so no one undoes someone else's work
    private void clearUndo() {
        volunteerCommands.clear();
        aidCommands.clear();
    }
}
