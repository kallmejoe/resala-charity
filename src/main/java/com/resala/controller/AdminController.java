package com.resala.controller;

import com.resala.admin.ActivityLog;
import com.resala.admin.AdminService;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.notification.EmailStrategy;
import com.resala.notification.NotificationStrategy;
import com.resala.notification.Notifier;
import com.resala.notification.SmsStrategy;
import com.resala.notification.SocialStrategy;

import java.util.ArrayList;
import java.util.List;

// mvc controller: users, lookup tables, the activity log and messages
public class AdminController implements AdminActions {

    private final AdminService admin;
    private final AuthService auth;
    private final Notifier notifier;
    private final EmailStrategy emailStrategy;
    private final ModelSubject model;

    public AdminController(AdminService admin, AuthService auth, Notifier notifier, EmailStrategy emailStrategy, ModelSubject model) {
        this.admin = admin;
        this.auth = auth;
        this.notifier = notifier;
        this.emailStrategy = emailStrategy;
        this.model = model;
    }

    @Override
    public List<User> users() {
        return admin.listUsers();
    }

    @Override
    public void changeRole(User user, Role role) {
        User changed = copy(user);
        changed.setRole(role);
        admin.manageUser(changed);
        model.notifyObservers();
    }

    @Override
    public void setActive(User user, boolean active) {
        User changed = copy(user);
        changed.setActive(active);
        admin.manageUser(changed);
        model.notifyObservers();
    }

    @Override
    public List<Object> lookups(String table) {
        return new ArrayList<>(admin.listLookups(table));
    }

    @Override
    public void addLookup(String table, String name) {
        admin.addLookup(table, name);
        model.notifyObservers();
    }

    @Override
    public void updateLookup(String table, long id, String name) {
        admin.updateLookup(table, id, name);
        model.notifyObservers();
    }

    @Override
    public void deleteLookup(String table, long id) {
        admin.deleteLookup(table, id);
        model.notifyObservers();
    }

    @Override
    public List<ActivityLog> activityLog() {
        return admin.viewActivityLog();
    }

    @Override
    public void sendMessage(long userId, String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Write a message first.");
        }
        if (auth.findById(userId) == null) {
            throw new IllegalArgumentException("User #" + userId + " not found.");
        }
        notifier.send(userId, text.trim());
        model.notifyObservers();
    }

    // strategy pattern: the admin picks how messages are sent
    @Override
    public void setChannel(String name) {
        String channel = name == null ? "" : name.toUpperCase();
        NotificationStrategy strategy;
        if (channel.equals("SMS")) {
            strategy = new SmsStrategy();
        } else if (channel.equals("SOCIAL")) {
            strategy = new SocialStrategy();
        } else {
            strategy = emailStrategy;
        }
        notifier.setStrategy(strategy);
        model.notifyObservers();
    }

    @Override
    public String channel() {
        return notifier.getStrategy().getName();
    }

    @Override
    public boolean emailConfigured() {
        return emailStrategy.isConfigured() || EmailStrategy.hasConfiguredApiKey();
    }

    @Override
    public String lastEmailStatus() {
        return emailStrategy.getLastDeliveryStatus();
    }

    // use a copy so the table only changes if saving works
    private static User copy(User u) {
        return new User(u.getId(), u.getUsername(), u.getEmail(), u.getPasswordHash(),
            u.getRole(), u.isActive(), u.getCreatedAt());
    }
}
