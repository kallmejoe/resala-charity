package com.resala.core;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// small helper to run sql
public final class Db {

    private Db() {}

    @FunctionalInterface
    public interface Row<T> {
        T map(ResultSet rs) throws SQLException;
    }

    // returns the new id
    public static long insert(Connection conn, String sql, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new IllegalStateException("No id returned for: " + sql);
        } catch (SQLException e) {
            throw new IllegalStateException(friendly(e), e);
        }
    }

    // returns how many rows changed
    public static int update(Connection conn, String sql, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(friendly(e), e);
        }
    }

    public static <T> List<T> list(Connection conn, String sql, Row<T> row, Object... params) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(row.map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(friendly(e), e);
        }
    }

    // returns the first row, or null if there is none
    public static <T> T first(Connection conn, String sql, Row<T> row, Object... params) {
        List<T> rows = list(conn, sql, row, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // returns the first row, or throws if there is none
    public static <T> T oneOrThrow(Connection conn, String sql, Row<T> row, String notFound, Object... params) {
        T first = first(conn, sql, row, params);
        if (first == null) {
            throw new IllegalArgumentException(notFound);
        }
        return first;
    }

    public static long count(Connection conn, String sql, Object... params) {
        Long n = first(conn, sql, rs -> rs.getLong(1), params);
        return n == null ? 0L : n;
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof java.time.LocalDate d) {
                ps.setString(i + 1, d.toString());
            } else if (p instanceof Boolean b) {
                ps.setInt(i + 1, b ? 1 : 0);
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    private static String friendly(SQLException e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("UNIQUE")) {
            return "That record already exists.";
        }
        if (m.contains("FOREIGN KEY")) {
            return "This record is linked to other records (it is still in use, or it points to something that does not exist).";
        }
        if (m.contains("CHECK")) {
            return "A value is out of the allowed range.";
        }
        return "Database error: " + m;
    }
}
