package com.resala.controller;

import com.resala.admin.ActivityLog;
import com.resala.auth.Role;
import com.resala.auth.User;

import java.util.List;

// users, lookup tables, the activity log and messages
// the real controller and its proxy both have these methods
public interface AdminActions {

    List<User> users();

    void changeRole(User user, Role role);

    void setActive(User user, boolean active);

    List<Object> lookups(String table);

    void addLookup(String table, String name);

    void updateLookup(String table, long id, String name);

    void deleteLookup(String table, long id);

    List<ActivityLog> activityLog();

    void sendMessage(long userId, String text);

    void setChannel(String name);

    String channel();

    boolean emailConfigured();

    String lastEmailStatus();
}
