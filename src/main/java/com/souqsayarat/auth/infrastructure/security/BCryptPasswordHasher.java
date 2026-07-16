package com.souqsayarat.auth.infrastructure.security;

import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class BCryptPasswordHasher implements PasswordHasher {

    // BCrypt only hashes the first 72 bytes; Spring Security's encoder rejects longer input.
    private static final int MAX_PASSWORD_BYTES = 72;

    private final PasswordEncoder delegate = new BCryptPasswordEncoder();

    /**
     * Hashes a plaintext password using BCrypt with Spring Security defaults.
     *
     * @param rawPassword plaintext password
     * @return BCrypt password hash
     * @throws ApplicationException when the password exceeds BCrypt's 72-byte input limit
     */
    @Override
    public String hash(String rawPassword) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ApplicationException(ErrorType.BAD_REQUEST,
                    "Password must not exceed %d bytes".formatted(MAX_PASSWORD_BYTES));
        }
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
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            return false;
        }
        return delegate.matches(rawPassword, passwordHash);
    }
}
