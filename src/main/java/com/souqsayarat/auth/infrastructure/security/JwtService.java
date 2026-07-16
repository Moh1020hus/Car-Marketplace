package com.souqsayarat.auth.infrastructure.security;

import com.souqsayarat.auth.application.port.TokenIssuer;
import com.souqsayarat.dealer.DealerRole;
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
     * Creates a signed JWT containing the dealer identifier, email, and authorization role.
     *
     * @param dealerId dealer identifier used as the token subject
     * @param email dealer email stored as a claim
     * @param role dealer authorization role
     * @return compact signed JWT
     */
    @Override
    public String generateToken(Long dealerId, String email, DealerRole role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(dealerId.toString())
                .claim("email", email)
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    /**
     * Validates a JWT and extracts its dealer subject and role without propagating token errors.
     *
     * <p>Tokens issued before the role claim was introduced remain least-privileged dealers
     * during the short access-token rollout window.</p>
     *
     * @param token compact JWT received from a client
     * @return dealer identity when validation succeeds, otherwise an empty optional
     */
    public Optional<JwtIdentity> parseIdentity(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String roleClaim = claims.get("role", String.class);
            DealerRole role = roleClaim == null
                    ? DealerRole.DEALER
                    : DealerRole.valueOf(roleClaim);
            return Optional.of(new JwtIdentity(Long.valueOf(claims.getSubject()), role));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Validated identity carried by an access token.
     *
     * @param dealerId dealer identifier stored as the token subject
     * @param role authorization role stored in the token
     */

    public record JwtIdentity(Long dealerId, DealerRole role) {
    }
}
