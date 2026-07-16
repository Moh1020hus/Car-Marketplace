package com.souqsayarat.auth.application;

import com.souqsayarat.auth.application.RefreshTokenService.IssuedTokens;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTests {

    @Mock
    private DealerRepository dealerRepository;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private GoogleAuthService googleAuthService;

    @Mock
    private LoginAttemptService loginAttemptService;

    private AuthService service;

    /**
     * Creates a fresh authentication service around Mockito-managed ports before each test.
     */
    @BeforeEach
    void setUp() {
        service = new AuthService(
                dealerRepository, passwordHasher, refreshTokenService, googleAuthService, loginAttemptService);
    }

    /**
     * Verifies successful local authentication and session-token issuance.
     */
    @Test
    void logsInLocalDealerAndIssuesTokenPair() {
        Dealer dealer = dealer("hash");
        when(loginAttemptService.isAllowed("dealer@example.com")).thenReturn(true);
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));
        when(passwordHasher.matches("password", "hash")).thenReturn(true);
        when(refreshTokenService.issue(dealer)).thenReturn(new IssuedTokens("jwt", "refresh"));

        assertThat(service.login("dealer@example.com", "password"))
                .isEqualTo(new IssuedTokens("jwt", "refresh"));
        verify(loginAttemptService).recordSuccess("dealer@example.com");
    }

    /**
     * Verifies correct local credentials cannot obtain a token before email confirmation.
     */
    @Test
    void rejectsUnverifiedLocalDealer() {
        Dealer dealer = dealer("hash");
        dealer.setEmailVerified(false);
        when(loginAttemptService.isAllowed("dealer@example.com")).thenReturn(true);
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));
        when(passwordHasher.matches("password", "hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login("dealer@example.com", "password"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.EMAIL_NOT_VERIFIED));
        verifyNoInteractions(refreshTokenService);
    }

    /**
     * Verifies that accounts without a local password cannot use password authentication.
     */
    @Test
    void rejectsPasswordLoginForGoogleOnlyAccount() {
        when(loginAttemptService.isAllowed("dealer@example.com")).thenReturn(true);
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com"))
                .thenReturn(Optional.of(dealer(null)));

        assertThatThrownBy(() -> service.login("dealer@example.com", "password"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED));
        verify(loginAttemptService).recordFailure("dealer@example.com");
        verifyNoInteractions(passwordHasher, refreshTokenService);
    }

    /**
     * Verifies a throttled account receives the uniform error without a repository lookup.
     */
    @Test
    void rejectsThrottledLoginWithUniformCredentialError() {
        when(loginAttemptService.isAllowed("dealer@example.com")).thenReturn(false);

        assertThatThrownBy(() -> service.login("dealer@example.com", "correct-password"))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED);
                    assertThat(exception.getMessage()).isEqualTo("Invalid credentials");
                });
        verifyNoInteractions(dealerRepository, passwordHasher, refreshTokenService);
    }

    /**
     * Verifies nonexistent accounts accumulate failures without changing the credential error.
     */
    @Test
    void recordsFailureForUnknownEmail() {
        when(loginAttemptService.isAllowed("missing@example.com")).thenReturn(true);
        when(dealerRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login("missing@example.com", "password"))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED);
                    assertThat(exception.getMessage()).isEqualTo("Invalid credentials");
                });
        verify(loginAttemptService).recordFailure("missing@example.com");
        verifyNoInteractions(passwordHasher, refreshTokenService);
    }

    /**
     * Verifies a banned local account cannot create a new session even with the right password.
     */
    @Test
    void rejectsBannedLocalDealerWithUniformCredentialError() {
        Dealer dealer = dealer("hash");
        dealer.setBannedAt(Instant.parse("2026-07-16T10:00:00Z"));
        when(loginAttemptService.isAllowed("dealer@example.com")).thenReturn(true);
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));
        when(passwordHasher.matches("password", "hash")).thenReturn(true);

        assertThatThrownBy(() -> service.login("dealer@example.com", "password"))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED);
                    assertThat(exception.getMessage()).isEqualTo("Invalid credentials");
                });
        verifyNoInteractions(refreshTokenService);
    }

    /**
     * Verifies a banned Google account cannot create a new session.
     */
    @Test
    void rejectsBannedGoogleDealerWithUniformCredentialError() {
        Dealer dealer = dealer(null);
        dealer.setBannedAt(Instant.parse("2026-07-16T10:00:00Z"));
        when(googleAuthService.authenticate("google-token")).thenReturn(dealer);

        assertThatThrownBy(() -> service.authenticateWithGoogle("google-token"))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED);
                    assertThat(exception.getMessage()).isEqualTo("Invalid credentials");
                });
        verifyNoInteractions(refreshTokenService);
    }

    /**
     * Verifies that Google authentication delegates identity rules and returns a token pair.
     */
    @Test
    void authenticatesGoogleDealerAndIssuesTokenPair() {
        Dealer dealer = dealer(null);
        when(googleAuthService.authenticate("google-token")).thenReturn(dealer);
        when(refreshTokenService.issue(dealer)).thenReturn(new IssuedTokens("jwt", "refresh"));

        AuthService.AuthenticatedDealer result = service.authenticateWithGoogle("google-token");

        assertThat(result.dealer()).isSameAs(dealer);
        assertThat(result.tokens()).isEqualTo(new IssuedTokens("jwt", "refresh"));
    }

    /**
     * Creates an in-memory dealer fixture for authentication unit tests.
     *
     * @param passwordHash password hash, or {@code null} for a Google-only account
     * @return dealer fixture
     */
    private Dealer dealer(String passwordHash) {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setName("Dealer");
        dealer.setEmail("dealer@example.com");
        dealer.setPasswordHash(passwordHash);
        dealer.setEmailVerified(true);
        return dealer;
    }
}
