package com.resala.auth;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

// passwords are saved as "salt:hash", never as plain text
public class PasswordHasher {

    public String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return HexFormat.of().formatHex(salt) + ":" + hashWithSalt(password, salt);
    }

    // hash the typed password with the same salt and compare
    public boolean verify(String password, String stored) {
        String[] parts = stored.split(":");
        if (password == null || parts.length != 2) {
            return false;
        }
        byte[] salt = HexFormat.of().parseHex(parts[0]);
        return hashWithSalt(password, salt).equals(parts[1]);
    }

    private String hashWithSalt(String password, byte[] salt) {
        try {
            // 100000 rounds make guessing passwords slow
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 100000, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return HexFormat.of().formatHex(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not hash the password.", e);
        }
    }
}
