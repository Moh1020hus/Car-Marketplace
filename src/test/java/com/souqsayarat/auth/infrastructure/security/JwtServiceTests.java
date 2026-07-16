package com.souqsayarat.auth.infrastructure.security;

import com.souqsayarat.dealer.DealerRole;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTests {

    private static final String SECRET =
            "test-signing-secret-that-is-long-enough-for-hmac-sha-256-validation";

    /**
     * Verifies signed tokens round-trip the dealer identifier and administrator role.
     */
    @Test
    void roundTripsDealerRoleClaim() {
        JwtService service = new JwtService(SECRET, 15);

        String token = service.generateToken(7L, "admin@example.com", DealerRole.ADMIN);

        assertThat(service.parseIdentity(token))
                .contains(new JwtService.JwtIdentity(7L, DealerRole.ADMIN));
    }

    /**
     * Verifies malformed bearer values never escape the parser as exceptions.
     */
    @Test
    void rejectsMalformedToken() {
        JwtService service = new JwtService(SECRET, 15);

        assertThat(service.parseIdentity("not-a-jwt")).isEmpty();
    }
}
