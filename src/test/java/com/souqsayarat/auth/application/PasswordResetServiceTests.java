package com.souqsayarat.auth.application;

import com.souqsayarat.auth.PasswordResetCode;
import com.souqsayarat.auth.PasswordResetCodeRepository;
import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import com.souqsayarat.support.RecordingCodeSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PasswordResetServiceTests {

    private static final Instant NOW = Instant.parse("2026-07-16T12:00:00Z");
    private static final String VALID_CODE = "123456";

    private DealerRepository dealerRepository;
    private PasswordResetCodeRepository codeRepository;
    private RecordingCodeSender codeSender;
    private RefreshTokenService refreshTokenService;
    private PasswordResetService service;

    /**
     * Creates the service under test with mocked persistence, a fake hasher, and a fixed clock.
     */
    @BeforeEach
    void setUp() {
        dealerRepository = mock(DealerRepository.class);
        codeRepository = mock(PasswordResetCodeRepository.class);
        codeSender = new RecordingCodeSender();
        refreshTokenService = mock(RefreshTokenService.class);
        service = new PasswordResetService(
                dealerRepository, codeRepository, fakeHasher(), () -> VALID_CODE,
                codeSender, refreshTokenService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies that a local account receives a code whose hash, purpose, and expiry are stored.
     */
    @Test
    void requestStoresHashedCodeAndSendsIt() {
        Dealer dealer = localDealer();
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));

        service.requestReset("dealer@example.com");

        verify(codeRepository).deleteByDealerIdAndPurpose(7L, VerificationPurpose.PASSWORD_RESET);
        verify(codeRepository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getCodeHash().equals("hash:" + VALID_CODE)
                        && saved.getPurpose() == VerificationPurpose.PASSWORD_RESET
                        && saved.getExpiresAt().equals(NOW.plus(Duration.ofMinutes(15)))));
        assertThat(codeSender.sentCodes()).singleElement().satisfies(sent -> {
            assertThat(sent.destination()).isEqualTo("dealer@example.com");
            assertThat(sent.code()).isEqualTo(VALID_CODE);
            assertThat(sent.purpose()).isEqualTo(VerificationPurpose.PASSWORD_RESET);
        });
    }

    /**
     * Verifies that requests for unknown emails complete silently without any delivery.
     */
    @Test
    void requestIgnoresUnknownEmail() {
        when(dealerRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        service.requestReset("ghost@example.com");

        verify(codeRepository, never()).save(any());
        assertThat(codeSender.sentCodes()).isEmpty();
    }

    /**
     * Verifies that Google-only accounts without a password are silently skipped.
     */
    @Test
    void requestIgnoresPasswordlessAccount() {
        Dealer googleOnly = localDealer();
        googleOnly.setPasswordHash(null);
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(googleOnly));

        service.requestReset("dealer@example.com");

        verify(codeRepository, never()).save(any());
        assertThat(codeSender.sentCodes()).isEmpty();
    }

    /**
     * Verifies that a valid code rotates the password and consumes the code.
     */
    @Test
    void confirmRotatesPasswordAndConsumesCode() {
        Dealer dealer = localDealer();
        PasswordResetCode resetCode = activeCode(dealer);
        stubLookups(dealer, resetCode);

        service.confirmReset("dealer@example.com", VALID_CODE, "brand-new-password");

        assertThat(dealer.getPasswordHash()).isEqualTo("hash:brand-new-password");
        assertThat(resetCode.getConsumedAt()).isEqualTo(NOW);
        assertThat(dealer.isEmailVerified()).isTrue();
        assertThat(resetCode.getAttempts()).isEqualTo(1);
        verify(refreshTokenService).revokeAll(7L);
    }

    /**
     * Verifies that a wrong code is rejected uniformly while still counting the attempt.
     */
    @Test
    void confirmRejectsWrongCodeAndCountsAttempt() {
        Dealer dealer = localDealer();
        PasswordResetCode resetCode = activeCode(dealer);
        stubLookups(dealer, resetCode);

        assertThatThrownBy(() -> service.confirmReset("dealer@example.com", "999999", "brand-new-password"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED));

        assertThat(resetCode.getAttempts()).isEqualTo(1);
        assertThat(dealer.getPasswordHash()).isEqualTo("hash:old-password");
        assertThat(resetCode.getConsumedAt()).isNull();
    }

    /**
     * Verifies that expired codes are rejected even when the code value is correct.
     */
    @Test
    void confirmRejectsExpiredCode() {
        Dealer dealer = localDealer();
        PasswordResetCode resetCode = activeCode(dealer);
        resetCode.setExpiresAt(NOW.minus(Duration.ofMinutes(1)));
        stubLookups(dealer, resetCode);

        assertThatThrownBy(() -> service.confirmReset("dealer@example.com", VALID_CODE, "brand-new-password"))
                .isInstanceOf(ApplicationException.class);
        assertThat(dealer.getPasswordHash()).isEqualTo("hash:old-password");
    }

    /**
     * Verifies that the attempt budget blocks the code even when finally guessed correctly.
     */
    @Test
    void confirmRejectsCodeAfterAttemptBudgetExhausted() {
        Dealer dealer = localDealer();
        PasswordResetCode resetCode = activeCode(dealer);
        resetCode.setAttempts(5);
        stubLookups(dealer, resetCode);

        assertThatThrownBy(() -> service.confirmReset("dealer@example.com", VALID_CODE, "brand-new-password"))
                .isInstanceOf(ApplicationException.class);
        assertThat(dealer.getPasswordHash()).isEqualTo("hash:old-password");
    }

    /**
     * Verifies that confirmation for an account without an active code fails uniformly.
     */
    @Test
    void confirmRejectsWhenNoActiveCodeExists() {
        Dealer dealer = localDealer();
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));
        when(codeRepository.findTopByDealerIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                7L, VerificationPurpose.PASSWORD_RESET)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmReset("dealer@example.com", VALID_CODE, "brand-new-password"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.getMessage()).isEqualTo("Invalid or expired verification code"));
    }

    /**
     * Verifies that confirmation for an unknown email fails with the same uniform error.
     */
    @Test
    void confirmRejectsUnknownEmail() {
        when(dealerRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmReset("ghost@example.com", VALID_CODE, "brand-new-password"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.getMessage()).isEqualTo("Invalid or expired verification code"));
    }

    /**
     * Stubs dealer and active-code lookups for confirmation scenarios.
     *
     * @param dealer stubbed account
     * @param resetCode stubbed active code
     */
    private void stubLookups(Dealer dealer, PasswordResetCode resetCode) {
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));
        when(codeRepository.findTopByDealerIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                7L, VerificationPurpose.PASSWORD_RESET)).thenReturn(Optional.of(resetCode));
    }

    /**
     * Creates a local dealer fixture with a known identifier and password hash.
     *
     * @return dealer fixture
     */
    private Dealer localDealer() {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setEmail("dealer@example.com");
        dealer.setPasswordHash("hash:old-password");
        return dealer;
    }

    /**
     * Creates an unconsumed, unexpired reset code holding the valid code's fake hash.
     *
     * @param dealer owning account
     * @return active reset-code fixture
     */
    private PasswordResetCode activeCode(Dealer dealer) {
        PasswordResetCode resetCode = new PasswordResetCode();
        resetCode.setDealer(dealer);
        resetCode.setCodeHash("hash:" + VALID_CODE);
        resetCode.setPurpose(VerificationPurpose.PASSWORD_RESET);
        resetCode.setExpiresAt(NOW.plus(Duration.ofMinutes(15)));
        return resetCode;
    }

    /**
     * Creates a deterministic hasher that prefixes values instead of applying real BCrypt.
     *
     * @return fake password hasher
     */
    private PasswordHasher fakeHasher() {
        return new PasswordHasher() {
            /**
             * Prefixes the raw value to produce a recognizable deterministic hash.
             *
             * @param rawPassword plaintext value
             * @return deterministic fake hash
             */
            @Override
            public String hash(String rawPassword) {
                return "hash:" + rawPassword;
            }

            /**
             * Matches by reproducing the deterministic fake hash.
             *
             * @param rawPassword plaintext value
             * @param passwordHash stored fake hash
             * @return {@code true} when the value produces the stored hash
             */
            @Override
            public boolean matches(String rawPassword, String passwordHash) {
                return ("hash:" + rawPassword).equals(passwordHash);
            }
        };
    }
}
