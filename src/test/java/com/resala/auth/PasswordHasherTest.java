package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    private PasswordHasher hasher = new PasswordHasher();

    @Test
    void onlyTheRightPasswordMatches() {
        String stored = hasher.hash("secret123");
        assertTrue(hasher.verify("secret123", stored));
        assertFalse(hasher.verify("wrong", stored));
        assertFalse(hasher.verify(null, stored));
    }

    @Test
    void samePasswordGetsADifferentHashEachTime() {
        assertNotEquals(hasher.hash("secret123"), hasher.hash("secret123"));
    }

    @Test
    void plainTextPasswordsAreNotAccepted() {
        assertFalse(hasher.verify("admin", "admin"));
    }
}
