package com.resala.controller;

import com.resala.admin.AdminService;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.notification.EmailStrategy;
import com.resala.notification.NotificationStrategy;
import com.resala.notification.Notifier;
import com.resala.notification.SmsStrategy;
import com.resala.notification.SocialStrategy;

import java.util.List;
import java.util.Map;

// mvc controller: users, lookup tables, the activity log and messages
public class AdminController implements Controller {

    public static final List<String> ACTIONS = List.of("users", "manageUser", "lookups", "addLookup", "updateLookup",
        "deleteLookup", "activityLog", "sendMessage", "setChannel", "channel", "emailConfigured", "lastEmailStatus");
    public static final List<String> ADMIN_ONLY = List.of("users", "manageUser", "lookups", "addLookup", "updateLookup",
        "deleteLookup", "activityLog", "sendMessage", "setChannel");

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
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "users":
                return admin.listUsers();
            case "manageUser":
                admin.manageUser(changedUser(in));
                model.notifyObservers();
                return null;
            case "lookups":
                return admin.listLookups(Input.str(in, "table"));
            case "addLookup":
                admin.addLookup(Input.str(in, "table"), Input.str(in, "name"));
                model.notifyObservers();
                return null;
            case "updateLookup":
                admin.updateLookup(Input.str(in, "table"), Input.lng(in, "id"), Input.str(in, "name"));
                model.notifyObservers();
                return null;
            case "deleteLookup":
                admin.deleteLookup(Input.str(in, "table"), Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "activityLog":
                return admin.viewActivityLog();
            case "sendMessage":
                sendMessage(Input.lng(in, "userId"), Input.str(in, "text"));
                model.notifyObservers();
                return null;
            case "setChannel":
                setChannel(Input.str(in, "channel"));
                model.notifyObservers();
                return null;
            case "channel":
                return notifier.getStrategy().getName();
            case "emailConfigured":
                return emailStrategy.isConfigured() || EmailStrategy.hasConfiguredApiKey();
            case "lastEmailStatus":
                return emailStrategy.getLastDeliveryStatus();
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    private void sendMessage(long userId, String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Write a message first.");
        }
        if (auth.findById(userId) == null) {
            throw new IllegalArgumentException("User #" + userId + " not found.");
        }
        notifier.send(userId, text.trim());
    }

    // strategy pattern: the admin picks how messages are sent
    private void setChannel(String name) {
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
    }

    // use a copy so the table only changes if saving works
    private static User changedUser(Map<String, Object> in) {
        User row = (User) in.get("user");
        User u = new User(row.getId(), row.getUsername(), row.getEmail(), row.getPasswordHash(),
            row.getRole(), row.isActive(), row.getCreatedAt());
        if (in.containsKey("role")) {
            u.setRole(Role.valueOf(Input.str(in, "role")));
        }
        if (in.containsKey("active")) {
            u.setActive(Input.bool(in, "active"));
        }
        return u;
    }
}
