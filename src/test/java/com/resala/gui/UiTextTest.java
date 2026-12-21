package com.resala.gui;

import com.resala.donation.CheckDonation;
import com.resala.donation.InKindDonation;
import com.resala.donation.OnlineDonation;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Text the screens build: local times, and donations with the same money format as everywhere else. */
class UiTextTest {

    @Test
    void utcTimesAreShownInLocalTime() {
        String expected = LocalDateTime.of(2026, 12, 18, 13, 5).atZone(ZoneOffset.UTC)
            .withZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        assertEquals(expected, Ui.localTime("2026-12-18 13:05:02"));
        assertEquals("yesterday", Ui.localTime("yesterday"));
        assertEquals("", Ui.localTime(null));
    }

    @Test
    void donationsAreDescribedWithThousandsSeparators() {
        LocalDate today = LocalDate.now();
        assertEquals("Online donation of 1,500.00 EGP", Ui.describe(new OnlineDonation(1, 1500, today, 0, null)));
        assertEquals("Check #CHK-1 from NBE for 20,000.00 EGP",
            Ui.describe(new CheckDonation(1, 20000, today, 0, "CHK-1", "NBE")));
        assertEquals("70 x Food boxes (worth 3,500.00 EGP)",
            Ui.describe(new InKindDonation(1, 3500, today, 0, "Food boxes", 70)));
    }
}
