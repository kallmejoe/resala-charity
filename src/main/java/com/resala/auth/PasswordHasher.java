package com.resala.auth;

public interface PasswordHasher {
    String hash(String plainPassword);
    boolean verify(String plainPassword, String storedHash);
}
