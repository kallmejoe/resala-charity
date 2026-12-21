package com.resala.admin;

/** One line of the audit log (who did what, when). */
public record AuditLog(long id, long userId, String action, String time) {
}
