package com.resala.admin;

import com.resala.auth.User;

import java.util.List;

// proxy pattern: what an admin can do
public interface AdminService {

    void manageUser(User user);

    List<User> listUsers();

    // table is event_types, skills or need_types
    List<?> listLookups(String table);

    void addLookup(String table, String name);

    void updateLookup(String table, long id, String name);

    void deleteLookup(String table, long id);

    List<AuditLog> viewAuditLog();
}
