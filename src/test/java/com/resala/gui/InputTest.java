package com.resala.gui;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputTest {

    @Test
    void readsWhatTheFormGives() {
        Map<String, Object> form = Map.of("title", " Iftar ", "date", "2026-12-24", "capacity", "50", "amount", "20.5",
            "available", true);
        assertEquals("Iftar", Input.str(form, "title"));
        assertEquals(LocalDate.of(2026, 12, 24), Input.date(form, "date"));
        assertEquals(50, Input.integer(form, "capacity"));
        assertEquals(20.5, Input.dbl(form, "amount"));
        assertTrue(Input.bool(form, "available"));
    }

    @Test
    void emptyFieldsAndWrongNumbers() {
        assertNull(Input.date(Map.of("date", ""), "date"));
        assertNull(Input.date(Map.of(), "date"));
        assertEquals(0, Input.integer(Map.of("capacity", ""), "capacity"));
        assertThrows(IllegalArgumentException.class, () -> Input.integer(Map.of("capacity", "ten"), "capacity"));
    }
}
