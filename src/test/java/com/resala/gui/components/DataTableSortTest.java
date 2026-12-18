package com.resala.gui.components;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Table columns sort numbers as numbers, everything else as text. */
class DataTableSortTest {

    @Test
    void moneyIdsAndCountsSortAsNumbers() {
        assertTrue(DataTable.compareCells("200.00 EGP", "1,000.00 EGP") < 0);
        assertTrue(DataTable.compareCells("#9", "#10") < 0);
        assertTrue(DataTable.compareCells("9", "10") < 0);
    }

    @Test
    void textAndDatesSortAsText() {
        assertTrue(DataTable.compareCells("2026-01-05", "2026-12-01") < 0);
        assertTrue(DataTable.compareCells("alice", "Bob") < 0);
        assertTrue(DataTable.compareCells(null, "a") < 0);
    }

    @Test
    void statusWordsBecomeColouredPills() {
        assertEquals("pill-amber", DataTable.toneOf("PENDING"));
        assertEquals("pill-green", DataTable.toneOf("PAID"));
        assertNull(DataTable.toneOf("Nile Foods Co."));
        assertEquals("In kind", DataTable.niceWord("IN_KIND"));
    }
}
