package com.resala.gui;

import com.resala.donation.Donation;
import com.resala.donation.OnlineDonation;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Small text and order rules of the admin pages. */
class AdminViewTextTest {

    @Test
    void donationsAreListedNewestFirst() {
        LocalDate today = LocalDate.now();
        Donation old = new OnlineDonation(1, 100, today.minusDays(30), 0, null);
        Donation recent = new OnlineDonation(1, 200, today, 0, null);
        Donation middle = new OnlineDonation(1, 300, today.minusDays(5), 0, null);
        List<Donation> sorted = AdminView.newestFirst(List.of(old, recent, middle));
        assertEquals(List.of(recent, middle, old), sorted);
    }

    @Test
    void auditLinesNameLookupTablesInWords() {
        assertEquals("Added 'Blood drive' to event types", AdminView.readableAudit("Added 'Blood drive' to event_types"));
        assertEquals("Deleted 'Food' from need types", AdminView.readableAudit("Deleted 'Food' from need_types"));
        assertEquals("Deleted need types #3", AdminView.readableAudit("Deleted need_types #3"));
    }
}
