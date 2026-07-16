package com.souqsayarat.auth.infrastructure.security;

import com.souqsayarat.auth.application.port.PasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BCryptPasswordHasher implements PasswordHasher {

    private final PasswordEncoder delegate = new BCryptPasswordEncoder();

    /**
     * Hashes a plaintext password using BCrypt with Spring Security defaults.
     *
     * @param rawPassword plaintext password
     * @return BCrypt password hash
     */
    @Override
    public String hash(String rawPassword) {
        return delegate.encode(rawPassword);
    }

    /**
     * Verifies a plaintext password against a stored BCrypt hash.
     *
     * @param rawPassword plaintext password
     * @param passwordHash stored BCrypt hash
     * @return {@code true} when the password matches
     */
    @Override
    public boolean matches(String rawPassword, String passwordHash) {
        return delegate.matches(rawPassword, passwordHash);
    }
}
