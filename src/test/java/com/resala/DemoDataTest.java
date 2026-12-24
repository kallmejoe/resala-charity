package com.resala;

import com.resala.core.Db;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// the demo data must keep working when the services change
class DemoDataTest {

    @Test
    void fillsAnEmptyDatabaseWithBelievableData() {
        Connection conn = TestDb.fresh();
        assertTrue(DemoData.isEmpty(conn));
        new DemoData(conn).fill();
        assertFalse(DemoData.isEmpty(conn));

        assertEquals(DemoData.MEMBERS.length + 2, Db.count(conn, "SELECT COUNT(*) FROM users"));
        assertTrue(Db.count(conn, "SELECT COUNT(*) FROM donations") > 100);
        for (String status : new String[] {"PLANNED", "OPEN", "ONGOING", "COMPLETED"}) {
            assertTrue(Db.count(conn, "SELECT COUNT(*) FROM events WHERE status = ?", status) > 0, status);
        }
        assertEquals(1, Db.count(conn, "SELECT COUNT(*) FROM payments WHERE status = 'FAILED'"));
        // some volunteers earned a certificate and some did not
        long earned = Db.count(conn, "SELECT COUNT(*) FROM (SELECT volunteer_id FROM volunteer_assignments GROUP BY volunteer_id HAVING SUM(hours) >= 20)");
        assertTrue(earned > 0 && earned < Db.count(conn, "SELECT COUNT(*) FROM volunteers"), "certificates: " + earned);
        // nothing happens in the future, and no family got aid before it was registered
        assertEquals(0, Db.count(conn, "SELECT COUNT(*) FROM donations WHERE donation_date > ?", LocalDate.now()));
        assertEquals(0, Db.count(conn, "SELECT COUNT(*) FROM distributions d JOIN beneficiaries b ON b.id = d.beneficiary_id WHERE d.date < b.registered_on"));

        TestApp.login(new com.resala.controller.AppController(conn), "sharqawy.wael", DemoData.PASSWORD);
    }
}
