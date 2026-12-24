package com.resala.gui;

import java.time.LocalDate;
import java.util.Map;

// reads the values the user typed in a form
final class Input {

    private Input() {}

    static String str(Map<String, Object> form, String key) {
        Object v = form.get(key);
        return v == null ? null : v.toString().trim();
    }

    static int integer(Map<String, Object> form, String key) {
        String v = str(form, key);
        if (v == null || v.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a whole number.");
        }
    }

    static double dbl(Map<String, Object> form, String key) {
        String v = str(form, key);
        if (v == null || v.isEmpty()) {
            return 0;
        }
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' is not a number.");
        }
    }

    static boolean bool(Map<String, Object> form, String key) {
        return Boolean.TRUE.equals(form.get(key));
    }

    static LocalDate date(Map<String, Object> form, String key) {
        String v = str(form, key);   // the form gives the date as text, like 2026-12-24
        if (v == null || v.isEmpty()) {
            return null;
        }
        return LocalDate.parse(v);
    }
}
