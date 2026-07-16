package com.souqsayarat.auth.application.port;

public interface PasswordHasher {

    /**
     * Produces a secure, non-reversible hash for a raw password.
     *
     * @param rawPassword plaintext password
     * @return encoded password hash
     */
    String hash(String rawPassword);

    /**
     * Checks whether a raw password corresponds to a previously generated hash.
     *
     * @param rawPassword plaintext password to verify
     * @param passwordHash persisted password hash
     * @return {@code true} when the password matches
     */
    boolean matches(String rawPassword, String passwordHash);
}
