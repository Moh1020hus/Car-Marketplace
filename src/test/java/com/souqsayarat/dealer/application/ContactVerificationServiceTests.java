package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.PasswordResetCode;
import com.souqsayarat.auth.PasswordResetCodeRepository;
import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.auth.application.RefreshTokenService.IssuedTokens;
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

class ContactVerificationServiceTests {

    private static final Instant NOW = Instant.parse("2026-07-16T12:00:00Z");
    private static final String VALID_CODE = "123456";

    private DealerRepository dealerRepository;
    private PasswordResetCodeRepository codeRepository;
    private RecordingCodeSender codeSender;
    private RefreshTokenService refreshTokenService;
    private ContactVerificationService service;

    /**
     * Creates the service under test with deterministic code generation and time.
     */
    @BeforeEach
    void setUp() {
        dealerRepository = mock(DealerRepository.class);
        codeRepository = mock(PasswordResetCodeRepository.class);
        codeSender = new RecordingCodeSender();
        refreshTokenService = mock(RefreshTokenService.class);
        service = new ContactVerificationService(
                dealerRepository,
                codeRepository,
                fakeHasher(),
                () -> VALID_CODE,
                codeSender,
                refreshTokenService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    /**
     * Verifies registration stores only the code hash and sends the plaintext code once.
     */
    @Test
    void startStoresHashedCodeAndSendsIt() {
        Dealer dealer = localDealer();

        service.startEmailVerification(dealer);

        verify(codeRepository).deleteByDealerIdAndPurpose(7L, VerificationPurpose.EMAIL_VERIFICATION);
        verify(codeRepository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getCodeHash().equals("hash:" + VALID_CODE)
                        && saved.getPurpose() == VerificationPurpose.EMAIL_VERIFICATION
                        && saved.getExpiresAt().equals(NOW.plus(Duration.ofMinutes(15)))));
        assertThat(codeSender.sentCodes()).singleElement().satisfies(sent -> {
            assertThat(sent.destination()).isEqualTo("dealer@example.com");
            assertThat(sent.code()).isEqualTo(VALID_CODE);
            assertThat(sent.purpose()).isEqualTo(VerificationPurpose.EMAIL_VERIFICATION);
        });
    }

    /**
     * Verifies resend remains silent and sends nothing when the email is unknown.
     */
    @Test
    void requestIgnoresUnknownEmail() {
        when(dealerRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        service.requestEmailVerification("ghost@example.com");

        verify(codeRepository, never()).save(any());
        assertThat(codeSender.sentCodes()).isEmpty();
    }

    /**
     * Verifies resend sends nothing after an account has already been verified.
     */
    @Test
    void requestIgnoresVerifiedAccount() {
        Dealer dealer = localDealer();
        dealer.setEmailVerified(true);
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));

        service.requestEmailVerification("dealer@example.com");

        verify(codeRepository, never()).save(any());
        assertThat(codeSender.sentCodes()).isEmpty();
    }

    /**
     * Verifies a valid code verifies the email, consumes the code, and starts the first session.
     */
    @Test
    void confirmVerifiesEmailAndIssuesTokenPair() {
        Dealer dealer = localDealer();
        PasswordResetCode verificationCode = activeCode(dealer);
        stubLookups(dealer, verificationCode);
        when(refreshTokenService.issue(dealer)).thenReturn(new IssuedTokens("jwt", "refresh"));

        IssuedTokens tokens = service.confirmEmailVerification("dealer@example.com", VALID_CODE);

        assertThat(tokens).isEqualTo(new IssuedTokens("jwt", "refresh"));
        assertThat(dealer.isEmailVerified()).isTrue();
        assertThat(verificationCode.getConsumedAt()).isEqualTo(NOW);
        assertThat(verificationCode.getAttempts()).isEqualTo(1);
    }

    /**
     * Verifies a wrong code is rejected uniformly and consumes one attempt without issuing a token.
     */
    @Test
    void confirmRejectsWrongCodeAndCountsAttempt() {
        Dealer dealer = localDealer();
        PasswordResetCode verificationCode = activeCode(dealer);
        stubLookups(dealer, verificationCode);

        assertThatThrownBy(() ->
                service.confirmEmailVerification("dealer@example.com", "999999"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED));

        assertThat(verificationCode.getAttempts()).isEqualTo(1);
        assertThat(dealer.isEmailVerified()).isFalse();
        verify(refreshTokenService, never()).issue(any());
    }

    /**
     * Verifies expired codes cannot verify an account.
     */
    @Test
    void confirmRejectsExpiredCode() {
        Dealer dealer = localDealer();
        PasswordResetCode verificationCode = activeCode(dealer);
        verificationCode.setExpiresAt(NOW);
        stubLookups(dealer, verificationCode);

        assertThatThrownBy(() ->
                service.confirmEmailVerification("dealer@example.com", VALID_CODE))
                .isInstanceOf(ApplicationException.class);

        assertThat(dealer.isEmailVerified()).isFalse();
    }

    /**
     * Stubs the dealer and active-code lookups used during confirmation.
     *
     * @param dealer unverified local account
     * @param verificationCode active code owned by the dealer
     */
    private void stubLookups(Dealer dealer, PasswordResetCode verificationCode) {
        when(dealerRepository.findByEmailIgnoreCase("dealer@example.com")).thenReturn(Optional.of(dealer));
        when(codeRepository.findTopByDealerIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                7L, VerificationPurpose.EMAIL_VERIFICATION)).thenReturn(Optional.of(verificationCode));
    }

    /**
     * Creates an unverified local dealer fixture.
     *
     * @return unverified local dealer
     */
    private Dealer localDealer() {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setEmail("dealer@example.com");
        dealer.setPasswordHash("hash:password");
        return dealer;
    }

    /**
     * Creates an unconsumed, unexpired email-verification code fixture.
     *
     * @param dealer account that owns the code
     * @return active verification code
     */
    private PasswordResetCode activeCode(Dealer dealer) {
        PasswordResetCode verificationCode = new PasswordResetCode();
        verificationCode.setDealer(dealer);
        verificationCode.setCodeHash("hash:" + VALID_CODE);
        verificationCode.setPurpose(VerificationPurpose.EMAIL_VERIFICATION);
        verificationCode.setExpiresAt(NOW.plus(Duration.ofMinutes(15)));
        return verificationCode;
    }

    /**
     * Creates a deterministic hasher for code-generation tests.
     *
     * @return fake password hasher
     */
    private PasswordHasher fakeHasher() {
        return new PasswordHasher() {
            /**
             * Prefixes the raw value to create a deterministic test hash.
             *
             * @param rawPassword plaintext value
             * @return prefixed fake hash
             */
            @Override
            public String hash(String rawPassword) {
                return "hash:" + rawPassword;
            }

            /**
             * Compares a raw value against its deterministic test hash.
             *
             * @param rawPassword plaintext value
             * @param passwordHash stored fake hash
             * @return whether the raw value produces the stored hash
             */
            @Override
            public boolean matches(String rawPassword, String passwordHash) {
                return ("hash:" + rawPassword).equals(passwordHash);
            }
        };
    }
}
