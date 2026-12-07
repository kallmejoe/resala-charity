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

public class DatabaseManager {

  private static final String SQLITE_PREFIX = "jdbc:sqlite:";

  private static DatabaseManager instance;

  private final Connection connection;

  private DatabaseManager() {
    String url = ConfigManager.getInstance().get("db.url");
    if (url == null || url.isBlank()) {
      throw new IllegalStateException("Missing db.url in config.properties");
    }

    createParentDirectory(url);

    try {
      connection = DriverManager.getConnection(url);

      Statement st = null;
      try {
        st = connection.createStatement();
        st.execute("PRAGMA foreign_keys = ON"); // SQLite foreign keys must be enabled for each connection.
      } catch (SQLException e) {
        throw new IllegalStateException("Failed to open database: " + url, e);
      } finally {
        try { if (st != null) st.close(); } catch (SQLException ignored) {}
      }

      runScript("/schema.sql");
      migrate(connection);
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to open database: " + url, e);
    }
  }

  public static synchronized DatabaseManager getInstance() {
    if (instance == null) {
      instance = new DatabaseManager();
    }
    return instance;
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

  private void runScript(String resourcePath) {
    String script = readResource(resourcePath).replaceAll("(?m)--.*$", "").trim();
    // Remove SQL comments before splitting statements.
    for (String sql : script.split(";")) {
      String statement = sql.trim();
      if (statement.isEmpty()) {
        continue;
      }
      Statement st = null;
      try {
        st = connection.createStatement();
        st.execute(statement);
      } catch (SQLException e) {
        throw new IllegalStateException("Failed to run " + resourcePath + " -> " + statement, e);
      } finally {
        try { if (st != null) st.close(); } catch (SQLException ignored) {}
      }
    }
  }

  private void migrate(Connection connection) {
    Statement st1 = null;
    try {
      st1 = connection.createStatement();
      st1.execute("ALTER TABLE payments ADD COLUMN fee_minor INTEGER NOT NULL DEFAULT 0");
    } catch (SQLException ignored) {
      // The column may already exist in a new database.
    } finally {
      try { if (st1 != null) st1.close(); } catch (SQLException ignored) {}
    }

    Statement st2 = null;
    try {
      st2 = connection.createStatement();
      st2.execute("ALTER TABLE event_registrations ADD COLUMN volunteer_id INTEGER REFERENCES volunteers(id)");
    } catch (SQLException ignored) {}
    finally {
      try { if (st2 != null) st2.close(); } catch (SQLException ignored) {}
    }

    Statement st3 = null;
    try {
      st3 = connection.createStatement();
      st3.execute("ALTER TABLE event_registrations ADD COLUMN skill_id INTEGER REFERENCES skills(id)");
    } catch (SQLException ignored) {}
    finally {
      try { if (st3 != null) st3.close(); } catch (SQLException ignored) {}
    }

    Statement st4 = null;
    try {
      st4 = connection.createStatement();
      st4.execute("ALTER TABLE events ADD COLUMN hours INTEGER NOT NULL DEFAULT 0");
    } catch (SQLException ignored) {}
    finally {
      try { if (st4 != null) st4.close(); } catch (SQLException ignored) {}
    }

    Statement st5 = null;
    try {
      st5 = connection.createStatement();
      st5.execute("""
          CREATE TABLE IF NOT EXISTS users (
            id            INTEGER PRIMARY KEY,
            username      TEXT    NOT NULL UNIQUE,
            email         TEXT    NOT NULL UNIQUE,
            password_hash TEXT    NOT NULL,
            role          TEXT    NOT NULL CHECK (role IN ('ADMIN','USER')),
            active        INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
            created_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
          )
          """);
    } catch (SQLException ignored) {
      // table already exists
    } finally {
      try { if (st5 != null) st5.close(); } catch (SQLException ignored) {}
    }
  }

  private String readResource(String resourcePath) {
    InputStream in = null;
    try {
      in = DatabaseManager.class.getResourceAsStream(resourcePath);
      if (in == null) {
        throw new IllegalStateException(resourcePath + " not found on classpath");
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to read " + resourcePath, e);
    } finally {
      try { if (in != null) in.close(); } catch (IOException ignored) {}
    }
  }

  private void createParentDirectory(String url) {
    if (!url.startsWith(SQLITE_PREFIX) || url.equals(SQLITE_PREFIX + ":memory:")) {
      return;
    }

    Path file = Path.of(url.substring(SQLITE_PREFIX.length())).toAbsolutePath();
    Path directory = file.getParent();
    if (directory == null) {
      return;
    }

    try {
      Files.createDirectories(directory);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to create " + directory, e);
    }
  }
}
