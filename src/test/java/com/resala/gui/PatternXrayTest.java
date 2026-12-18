package com.resala.gui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The X-ray names the patterns an action really goes through. */
class PatternXrayTest {

    @Test
    void aCheckDonationGoesThroughCommandFactoryAndStrategy() {
        List<String[]> steps = PatternXray.stepsFor("donate", Map.of("type", "CHECK"));
        assertEquals("MVC", steps.get(0)[0]);
        assertEquals("Facade", steps.get(1)[0]);
        assertEquals("Command", steps.get(2)[0]);
        assertEquals("Factory Method", steps.get(3)[0]);
        assertTrue(steps.get(3)[1].startsWith("CheckDonationCreator"));
        assertEquals("Observer", steps.get(steps.size() - 1)[0]);
    }

    @Test
    void readingAListIsNotShown() {
        assertNull(PatternXray.stepsFor("listDonors", Map.of()));
        assertEquals("Register for event", PatternXray.titleOf("registerForEvent"));
    }
}
