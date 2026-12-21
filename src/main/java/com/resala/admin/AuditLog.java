package com.resala.admin;

// one line in the audit log
public record AuditLog(long id, long userId, String action, String time) {
}
