package com.resala.controller;

import com.resala.auth.SessionManager;
import com.resala.auth.User;
import com.resala.notification.Message;

import java.util.List;

// protection proxy: checks who is logged in, then calls the real controller
public class AccountControllerProxy implements AccountActions {

    private final AccountActions real;
    private final SessionManager session;

    public AccountControllerProxy(AccountActions real, SessionManager session) {
        this.real = real;
        this.session = session;
    }

    @Override
    public User login(String username, String password) {
        return real.login(username, password);
    }

    @Override
    public void logout() {
        real.logout();
    }

    @Override
    public User register(String username, String email, String password) {
        return real.register(username, email, password);
    }

    @Override
    public List<Message> inbox() {
        session.requireLogin();
        return real.inbox();
    }
}
