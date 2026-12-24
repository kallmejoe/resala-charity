package com.resala.controller;

import com.resala.auth.User;
import com.resala.notification.Message;

import java.util.List;

// log in, log out, sign up and the inbox
// the real controller and its proxy both have these methods
public interface AccountActions {

    User login(String username, String password);

    void logout();

    User register(String username, String email, String password);

    List<Message> inbox();
}
