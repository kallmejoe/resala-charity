package com.resala.event;

import com.resala.model.EventType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class EventTypeService {

  private final Connection conn;

  public EventTypeService(Connection c) {
    this.conn = c;
  }

  public List<EventType> findAll() {
    List<EventType> list = new ArrayList<>();
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM event_types ORDER BY name");
      rs = ps.executeQuery();
      while (rs.next()) {
        list.add(new EventType(rs.getInt("id"), rs.getString("name")));
      }
    }catch (SQLException e){
      throw new RuntimeException(e.getMessage(), e);
    }
    finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return list;
  }

  public EventType getById(int id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM event_types WHERE id=?");
      ps.setInt(1, id);
      rs = ps.executeQuery();
      if (rs.next()) {
        return new EventType(rs.getInt("id"), rs.getString("name"));
      }
    }catch (SQLException e){
      throw new RuntimeException(e.getMessage(), e);
    }finally {
        try { if (rs != null) rs.close(); } catch (SQLException e) {}
        try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw  new IllegalArgumentException("No event type with id " + id);
  }

  public EventType create(String name) {
    String clean = requireName(name);
    checkUnique(clean, -1);
    PreparedStatement ps = null;
    ResultSet keys = null;
    try {
      ps = conn.prepareStatement("INSERT INTO event_types (name) VALUES (?)", new String[]{"id"});
      ps.setString(1, clean);
      ps.executeUpdate();
      keys = ps.getGeneratedKeys();
      if (keys.next()) {
        return new EventType(keys.getInt(1), clean);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (keys != null) keys.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    throw new RuntimeException("No generated keys returned");
  }

  public EventType rename(int id, String newName) {
    getById(id);
    String clean = requireName(newName);
    checkUnique(clean, id);
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("UPDATE event_types SET name=? WHERE id=?");
      ps.setString(1, clean);
      ps.setInt(2, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        throw new IllegalArgumentException("Event type not found: #" + id);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
    return getById(id);
  }

  public void delete(int id) {
    getById(id);
    if (isInUse(id)) {
      throw new IllegalStateException("Cannot delete event type #" + id + ": it is used by one or more events.");
    }
    PreparedStatement ps = null;
    try {
      ps = conn.prepareStatement("DELETE FROM event_types WHERE id=?");
      ps.setInt(1, id);
      int deleted = ps.executeUpdate();
      if (deleted == 0) {
        throw new IllegalArgumentException("Event type not found: #" + id);
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  private String requireName(String name) {
    if (name == null || name.isBlank())
      throw new IllegalArgumentException("Event type name is required.");
    return name.trim();
  }

  private void checkUnique(String name, int excludeId) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT * FROM event_types WHERE name = ? COLLATE NOCASE");
      ps.setString(1, name);
      rs = ps.executeQuery();
      if (rs.next()) {
        int existingId = rs.getInt("id");
        if (existingId != excludeId) {
          throw new IllegalArgumentException("Event type already exists: \"" + name + "\"");
        }
      }
    } catch (SQLException e) {
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    } finally {
      try { if (rs != null) rs.close(); } catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}
    }
  }

  private boolean isInUse(int id) {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try {
      ps = conn.prepareStatement("SELECT COUNT(*) FROM events WHERE event_type_id=?");
      ps.setInt(1, id);
      rs = ps.executeQuery();
      if(rs.next()){
        return rs.getInt(1) > 0;
      }
    }
    catch (SQLException e){
      throw new RuntimeException("Database error: " + e.getMessage(), e);
    }finally {
      try {
          if(rs != null)rs.close();
      }  catch (SQLException e) {}
      try { if (ps != null) ps.close(); } catch (SQLException e) {}

    }
    return false;
  }
}
