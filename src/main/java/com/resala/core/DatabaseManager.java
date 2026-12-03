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
    migratePaymentsTable(connection);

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
  }

  private void migratePaymentsTable(Connection connection) {
    boolean hasMinorColumn = false;
    try (Statement st = connection.createStatement();
         java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(payments)")) {
      while (rs.next()) {
        if ("amount_minor".equalsIgnoreCase(rs.getString("name"))) {
          hasMinorColumn = true;
          break;
        }
      }
    } catch (SQLException ignored) {
      return;
    }

    if (!hasMinorColumn) {
      return;
    }

    try (Statement st = connection.createStatement()) {
      st.execute(
          "CREATE TABLE payments_migrated (" +
          "id INTEGER PRIMARY KEY," +
          "payer_type TEXT NOT NULL," +
          "payer_id INTEGER NOT NULL," +
          "amount REAL NOT NULL CHECK (amount > 0)," +
          "fee REAL NOT NULL DEFAULT 0 CHECK (fee >= 0)," +
          "currency TEXT NOT NULL DEFAULT 'EGP' CHECK (currency = 'EGP')," +
          "payment_method_id INTEGER NOT NULL REFERENCES payment_methods(id)," +
          "status TEXT NOT NULL CHECK (status IN ('PENDING','PAID','FAILED'))," +
          "failure_code TEXT," +
          "failure_message TEXT," +
          "notes TEXT," +
          "reference_type TEXT," +
          "reference_id INTEGER," +
          "created_at TEXT NOT NULL," +
          "updated_at TEXT NOT NULL," +
          "paid_at TEXT," +
          "CHECK (status <> 'PAID' OR (reference_type IS NOT NULL AND reference_id IS NOT NULL AND paid_at IS NOT NULL))," +
          "CHECK (status <> 'FAILED' OR failure_code IS NOT NULL)," +
          "CHECK (status = 'FAILED' OR failure_code IS NULL))");
      st.execute(
          "INSERT INTO payments_migrated (id, payer_type, payer_id, amount, fee, currency, payment_method_id, status, " +
          "failure_code, failure_message, notes, reference_type, reference_id, created_at, updated_at, paid_at) " +
          "SELECT id, payer_type, payer_id, amount_minor / 100.0, fee_minor / 100.0, currency, payment_method_id, status, " +
          "failure_code, failure_message, notes, reference_type, reference_id, created_at, updated_at, paid_at FROM payments");
      st.execute("DROP TABLE payments");
      st.execute("ALTER TABLE payments_migrated RENAME TO payments");
      st.execute("CREATE INDEX IF NOT EXISTS idx_payments_payer_created ON payments(payer_type, payer_id, created_at DESC)");
      st.execute("CREATE INDEX IF NOT EXISTS idx_payments_status_created ON payments(status, created_at)");
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to migrate payments table", e);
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
