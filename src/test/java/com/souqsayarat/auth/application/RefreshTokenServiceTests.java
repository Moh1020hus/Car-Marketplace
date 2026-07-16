package com.souqsayarat.auth.application;

import com.souqsayarat.auth.RefreshToken;
import com.souqsayarat.auth.RefreshTokenRepository;
import com.souqsayarat.auth.application.RefreshTokenService.IssuedTokens;
import com.souqsayarat.auth.application.port.TokenIssuer;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefreshTokenServiceTests {

    private static final Instant NOW = Instant.parse("2026-07-16T12:00:00Z");

    private RefreshTokenRepository refreshTokenRepository;
    private TokenIssuer tokenIssuer;
    private RefreshTokenService service;

    /**
     * Creates the service under test with mocked persistence and a fixed clock.
     */
    @BeforeEach
    void setUp() {
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        tokenIssuer = mock(TokenIssuer.class);
        service = new RefreshTokenService(
                refreshTokenRepository, tokenIssuer, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies that a new session stores only a hash with a fresh family and 30-day expiry.
     */
    @Test
    void issueStoresHashedTokenAndReturnsRawPair() {
        Dealer dealer = dealer();
        when(tokenIssuer.generateToken(7L, "dealer@example.com", DealerRole.DEALER)).thenReturn("jwt");

        IssuedTokens tokens = service.issue(dealer);

        RefreshToken saved = capturedSave();
        assertThat(tokens.accessToken()).isEqualTo("jwt");
        assertThat(tokens.refreshToken()).isNotBlank().isNotEqualTo(saved.getTokenHash());
        assertThat(saved.getTokenHash()).hasSize(64).matches("[0-9a-f]+");
        assertThat(saved.getFamilyId()).isNotBlank();
        assertThat(saved.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
        assertThat(saved.getRevokedAt()).isNull();
    }

    /**
     * Verifies that rotation retires the presented token and issues a same-family successor.
     */
    @Test
    void rotateRevokesCurrentTokenAndIssuesSuccessor() {
        Dealer dealer = dealer();
        when(tokenIssuer.generateToken(7L, "dealer@example.com", DealerRole.DEALER)).thenReturn("jwt", "jwt-2");
        IssuedTokens first = service.issue(dealer);
        RefreshToken stored = capturedSave();
        when(refreshTokenRepository.findByTokenHash(stored.getTokenHash()))
                .thenReturn(Optional.of(stored));

        IssuedTokens rotated = service.rotate(first.refreshToken());

        assertThat(rotated.accessToken()).isEqualTo("jwt-2");
        assertThat(rotated.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(stored.getRevokedAt()).isEqualTo(NOW);
        RefreshToken successor = capturedSave();
        assertThat(successor.getFamilyId()).isEqualTo(stored.getFamilyId());
        assertThat(successor.getRevokedAt()).isNull();
    }

    /**
     * Verifies that presenting an already-rotated token revokes its whole family.
     */
    @Test
    void rotateOfRevokedTokenRevokesEntireFamily() {
        Dealer dealer = dealer();
        RefreshToken revoked = storedToken(dealer, "family-1");
        revoked.setRevokedAt(NOW.minus(Duration.ofMinutes(5)));
        RefreshToken activeSuccessor = storedToken(dealer, "family-1");
        when(refreshTokenRepository.findByTokenHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.of(revoked));
        when(refreshTokenRepository.findAllByFamilyIdAndRevokedAtIsNull("family-1"))
                .thenReturn(List.of(activeSuccessor));

        assertThatThrownBy(() -> service.rotate("raw-value-of-revoked"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED));

        assertThat(activeSuccessor.getRevokedAt()).isEqualTo(NOW);
        verify(tokenIssuer, never()).generateToken(7L, "dealer@example.com", DealerRole.DEALER);
    }

    /**
     * Verifies that expired tokens are rejected uniformly without issuing anything.
     */
    @Test
    void rotateRejectsExpiredToken() {
        Dealer dealer = dealer();
        RefreshToken expired = storedToken(dealer, "family-1");
        expired.setExpiresAt(NOW.minus(Duration.ofSeconds(1)));
        when(refreshTokenRepository.findByTokenHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.rotate("raw-value-of-expired"))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Invalid refresh token");
        verify(tokenIssuer, never()).generateToken(7L, "dealer@example.com", DealerRole.DEALER);
    }

    /**
     * Verifies that unknown tokens are rejected with the same uniform error.
     */
    @Test
    void rotateRejectsUnknownToken() {
        when(refreshTokenRepository.findByTokenHash(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotate("unknown-raw-token"))
                .isInstanceOf(ApplicationException.class)
                .hasMessage("Invalid refresh token");
    }

    /**
     * Verifies that logout revokes the owner's token family and ignores other owners.
     */
    @Test
    void revokeOnlyActsOnTokensOwnedByCaller() {
        Dealer dealer = dealer();
        when(tokenIssuer.generateToken(7L, "dealer@example.com", DealerRole.DEALER)).thenReturn("jwt");
        IssuedTokens tokens = service.issue(dealer);
        RefreshToken stored = capturedSave();
        when(refreshTokenRepository.findByTokenHash(stored.getTokenHash()))
                .thenReturn(Optional.of(stored));
        when(refreshTokenRepository.findAllByFamilyIdAndRevokedAtIsNull(stored.getFamilyId()))
                .thenReturn(List.of(stored));

        service.revoke(tokens.refreshToken(), 99L);
        assertThat(stored.getRevokedAt()).isNull();

        service.revoke(tokens.refreshToken(), 7L);
        assertThat(stored.getRevokedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies that revoking all sessions marks every active token of the dealer.
     */
    @Test
    void revokeAllRevokesEveryActiveToken() {
        Dealer dealer = dealer();
        RefreshToken first = storedToken(dealer, "family-1");
        RefreshToken second = storedToken(dealer, "family-2");
        when(refreshTokenRepository.findAllByDealerIdAndRevokedAtIsNull(7L))
                .thenReturn(List.of(first, second));

        service.revokeAll(7L);

        assertThat(first.getRevokedAt()).isEqualTo(NOW);
        assertThat(second.getRevokedAt()).isEqualTo(NOW);
    }

    /**
     * Returns the most recently saved refresh token entity.
     *
     * @return captured entity passed to the repository
     */
    private RefreshToken capturedSave() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    /**
     * Creates a stored token fixture with a valid expiry in the given family.
     *
     * @param dealer token owner
     * @param familyId rotation family identifier
     * @return unrevoked token fixture
     */
    private RefreshToken storedToken(Dealer dealer, String familyId) {
        RefreshToken token = new RefreshToken();
        token.setDealer(dealer);
        token.setTokenHash("hash-" + familyId + "-" + System.nanoTime());
        token.setFamilyId(familyId);
        token.setExpiresAt(NOW.plus(Duration.ofDays(30)));
        return token;
    }

    /**
     * Creates a dealer fixture for session tests.
     *
     * @return dealer fixture
     */
    private Dealer dealer() {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setEmail("dealer@example.com");
        dealer.setEmailVerified(true);
        return dealer;
    }
}
