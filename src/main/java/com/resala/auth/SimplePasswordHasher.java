package com.resala.auth;

public class SimplePasswordHasher implements PasswordHasher {

    @Override
    public String hash(String plainPassword) {
        if (plainPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        return plainPassword; // Demo only — replace with bcrypt/PBKDF2 before production
    }

    @Override
    public boolean verify(String plainPassword, String storedHash) {
        return plainPassword != null && plainPassword.equals(storedHash);
    }
}
