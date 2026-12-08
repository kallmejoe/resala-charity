package com.resala.admin;

import com.resala.auth.User;

import java.util.List;

/** PROXY subject: everything an admin can manage. Both the real service and the proxy implement it. */
public interface AdminService {

    void manageUser(User user);

    List<User> listUsers();

    /** table: event_types, skills or need_types. */
    List<?> listLookups(String table);

    void addLookup(String table, String name);

    void updateLookup(String table, long id, String name);

    void deleteLookup(String table, long id);

    List<AuditLog> viewAuditLog();
}
