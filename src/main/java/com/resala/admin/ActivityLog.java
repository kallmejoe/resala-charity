package com.resala.admin;

// one line in the activity log
public record ActivityLog(long id, long userId, String action, String time) {
}
