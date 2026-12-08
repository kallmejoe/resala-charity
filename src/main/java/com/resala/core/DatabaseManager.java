package com.resala.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * SINGLETON (like Head First's ChocolateBoiler): one shared SQLite connection for the whole app.
 * Private constructor, static uniqueInstance, static getInstance().
 */
public class DatabaseManager {

    private static final String SQLITE_PREFIX = "jdbc:sqlite:";

    private static DatabaseManager uniqueInstance;

    private final Connection connection;

    private DatabaseManager() {
        String url = ConfigManager.getInstance().get("db.url");
        if (url == null || url.isBlank()) {
            throw new IllegalStateException("Missing db.url in config.properties");
        }
        createParentDirectory(url);
        try {
            connection = DriverManager.getConnection(url);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to open database: " + url, e);
        }
        createSchema(connection);
    }

    public static synchronized DatabaseManager getInstance() {
        if (uniqueInstance == null) {
            uniqueInstance = new DatabaseManager();
        }
        return uniqueInstance;
    }

    public Connection getConnection() {
        return connection;
    }

    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to close database", e);
        }
    }

    /** Runs schema.sql on any connection (the app's file database, or an in-memory one in tests). */
    public static void createSchema(Connection conn) {
        String script = readResource("/schema.sql").replaceAll("(?m)--.*$", "");
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            for (String sql : script.split(";")) {
                if (!sql.isBlank()) {
                    st.execute(sql.trim());
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create the database schema: " + e.getMessage(), e);
        }
    }

    private static String readResource(String path) {
        try (InputStream in = DatabaseManager.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException(path + " not found on classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read " + path, e);
        }
    }

    private static void createParentDirectory(String url) {
        if (!url.startsWith(SQLITE_PREFIX)) {
            return;
        }
        String file = url.substring(SQLITE_PREFIX.length());
        if (file.isBlank() || file.startsWith(":memory:")) {
            return;
        }
        Path parent = Path.of(file).toAbsolutePath().getParent();
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create database directory: " + parent, e);
        }
    }
}
