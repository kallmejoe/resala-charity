package com.resala.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    @Test
    void hashAndVerifyRoundTrip() {
        PasswordHasher hasher = new SimplePasswordHasher();
        String hash = hasher.hash("secret123");

        assertNotNull(hash);
        assertTrue(hasher.verify("secret123", hash));
        assertFalse(hasher.verify("wrong", hash));
        assertFalse(hasher.verify(null, hash));
    }

    @Test
    void hashRejectsNull() {
        PasswordHasher hasher = new SimplePasswordHasher();
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(null));
    }
}
