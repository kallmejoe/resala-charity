package com.resala.gui;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Times from the database (UTC) are shown in local time. */
class UiTextTest {

    @Test
    void utcTimesAreShownInLocalTime() {
        String expected = LocalDateTime.of(2026, 12, 18, 13, 5).atZone(ZoneOffset.UTC)
            .withZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        assertEquals(expected, Ui.localTime("2026-12-18 13:05:02"));
        assertEquals("yesterday", Ui.localTime("yesterday"));
        assertEquals("", Ui.localTime(null));
    }
}
