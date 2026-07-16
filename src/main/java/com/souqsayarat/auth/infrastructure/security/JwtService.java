package com.souqsayarat.auth.infrastructure.security;

import com.souqsayarat.auth.application.port.TokenIssuer;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService implements TokenIssuer {

    private final SecretKey key;
    private final long expirationMinutes;

    /**
     * Creates the JWT adapter from the configured signing secret and expiration duration.
     *
     * @param secret HMAC signing secret
     * @param expirationMinutes token lifetime in minutes
     */
    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-minutes}") long expirationMinutes
    ) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMinutes = expirationMinutes;
    }

    /**
     * Creates a signed JWT containing the dealer identifier and email.
     *
     * @param dealerId dealer identifier used as the token subject
     * @param email dealer email stored as a claim
     * @return compact signed JWT
     */
    @Override
    public String generateToken(Long dealerId, String email) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(dealerId.toString())
                .claim("email", email)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    /**
     * Validates a JWT and extracts its dealer subject without propagating malformed-token errors.
     *
     * @param token compact JWT received from a client
     * @return dealer identifier when validation succeeds, otherwise an empty optional
     */
    public Optional<Long> parseDealerId(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(Long.valueOf(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
