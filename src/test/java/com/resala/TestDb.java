package com.resala;

import com.resala.core.DatabaseManager;
import com.resala.core.Db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

// a new empty database for each test
public final class TestDb {

    private TestDb() {}

    public static Connection fresh() {
        try {
            Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:");
            DatabaseManager.createSchema(conn);
            return conn;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public static long user(Connection conn, String name) {
        return Db.insert(conn, "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'USER')",
            name, name + "@test.local", "pw");
    }

    public static long lookup(Connection conn, String table, String name) {
        return Db.oneOrThrow(conn, "SELECT id FROM " + table + " WHERE name = ?", rs -> rs.getLong(1),
            "No row named '" + name + "' in " + table + ".", name);
    }
}
