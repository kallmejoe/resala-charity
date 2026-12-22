package com.resala.controller;

import com.resala.admin.EventType;
import com.resala.admin.Skill;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// reads the values the gui sent with an action
public final class Input {

    private Input() {}

    public static String str(Map<String, Object> in, String key) {
        Object v = in.get(key);
        return v == null ? null : v.toString().trim();
    }

    public static long lng(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v == null || v.toString().isBlank()) {
            return 0;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return Long.parseLong(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a whole number.");
        }
    }

    public static int integer(Map<String, Object> in, String key) {
        return (int) lng(in, key);
    }

    public static double dbl(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v == null || v.toString().isBlank()) {
            return 0;
        }
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        try {
            return Double.parseDouble(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a number.");
        }
    }

    public static boolean bool(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        return v != null && Boolean.parseBoolean(v.toString());
    }

    // missing means yes
    public static boolean boolOrTrue(Map<String, Object> in, String key) {
        return !in.containsKey(key) || bool(in, key);
    }

    public static LocalDate date(Map<String, Object> in, String key) {
        Object v = in.get(key);
        if (v instanceof LocalDate) {
            return (LocalDate) v;
        }
        if (v == null || v.toString().isBlank()) {
            return null;
        }
        return LocalDate.parse(v.toString().trim());
    }

    public static List<Skill> skills(Map<String, Object> in) {
        List<Skill> out = new ArrayList<>();
        Object v = in.get("skills");
        if (v instanceof Skill) {
            out.add((Skill) v);
        } else if (v instanceof List) {
            for (Object item : (List<?>) v) {
                if (item instanceof Skill) {
                    out.add((Skill) item);
                }
            }
        }
        return out;
    }

    public static List<EventType> eventTypes(Map<String, Object> in) {
        List<EventType> out = new ArrayList<>();
        Object v = in.get("preferences");
        if (v instanceof EventType) {
            out.add((EventType) v);
        } else if (v instanceof List) {
            for (Object item : (List<?>) v) {
                if (item instanceof EventType) {
                    out.add((EventType) item);
                }
            }
        }
        return out;
    }
}
