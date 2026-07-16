package com.souqsayarat.auth.application;

import com.souqsayarat.auth.PasswordResetCode;
import com.souqsayarat.auth.PasswordResetCodeRepository;
import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.port.CodeGenerator;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.auth.application.port.VerificationCodeSender;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public class PasswordResetService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 5;

    private final DealerRepository dealerRepository;
    private final PasswordResetCodeRepository passwordResetCodeRepository;
    private final PasswordHasher passwordHasher;
    private final CodeGenerator codeGenerator;
    private final VerificationCodeSender codeSender;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    /**
     * Creates the password-reset use case with persistence, hashing, code, and delivery ports.
     *
     * @param dealerRepository repository used to resolve accounts by email
     * @param passwordResetCodeRepository repository for one-time reset codes
     * @param passwordHasher abstraction used to hash codes and the replacement password
     * @param codeGenerator abstraction producing unpredictable one-time codes
     * @param codeSender abstraction delivering codes to the account email
     * @param refreshTokenService service revoking sessions after a successful reset
     * @param clock clock used for expiry decisions
     */
    public PasswordResetService(DealerRepository dealerRepository,
                                PasswordResetCodeRepository passwordResetCodeRepository,
                                PasswordHasher passwordHasher,
                                CodeGenerator codeGenerator,
                                VerificationCodeSender codeSender,
                                RefreshTokenService refreshTokenService,
                                Clock clock) {
        this.dealerRepository = dealerRepository;
        this.passwordResetCodeRepository = passwordResetCodeRepository;
        this.passwordHasher = passwordHasher;
        this.codeGenerator = codeGenerator;
        this.codeSender = codeSender;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
    }

    /**
     * Issues and delivers a reset code when the email belongs to a local account.
     *
     * <p>The outcome is indistinguishable to the caller whether the account exists or not, so
     * this endpoint cannot be used to enumerate registered emails. Google-only accounts have
     * no password to reset and are skipped the same silent way.</p>
     *
     * @param email address the caller claims to own
     */
    @Transactional
    public void requestReset(String email) {
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElse(null);
        if (dealer == null || dealer.getPasswordHash() == null) {
            LOGGER.info("Ignoring password-reset request for unknown or password-less account");
            return;
        }

        passwordResetCodeRepository.deleteByDealerIdAndPurpose(
                dealer.getId(), VerificationPurpose.PASSWORD_RESET);

        String code = codeGenerator.generate();
        PasswordResetCode resetCode = new PasswordResetCode();
        resetCode.setDealer(dealer);
        resetCode.setCodeHash(passwordHasher.hash(code));
        resetCode.setPurpose(VerificationPurpose.PASSWORD_RESET);
        resetCode.setExpiresAt(clock.instant().plus(CODE_LIFETIME));
        passwordResetCodeRepository.save(resetCode);

        codeSender.send(dealer.getEmail(), code, VerificationPurpose.PASSWORD_RESET);
    }

    /**
     * Replaces the account password when the presented one-time code is valid.
     *
     * <p>All failures produce the same unauthorized error so the endpoint reveals nothing
     * about which check failed. The transaction is configured not to roll back on that
     * error so failed-attempt counters survive the rejection.</p>
     *
     * @param email address of the account being reset
     * @param code one-time code received by the account owner
     * @param newPassword replacement password
     * @throws ApplicationException when the account, code, expiry, or attempt budget is invalid
     */
    @Transactional(noRollbackFor = ApplicationException.class)
    public void confirmReset(String email, String code, String newPassword) {
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email)
                .orElseThrow(this::invalidCode);

        PasswordResetCode resetCode = passwordResetCodeRepository
                .findTopByDealerIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                        dealer.getId(), VerificationPurpose.PASSWORD_RESET)
                .orElseThrow(this::invalidCode);

        Instant now = clock.instant();
        if (now.isAfter(resetCode.getExpiresAt()) || resetCode.getAttempts() >= MAX_ATTEMPTS) {
            throw invalidCode();
        }

        resetCode.setAttempts(resetCode.getAttempts() + 1);
        if (!passwordHasher.matches(code, resetCode.getCodeHash())) {
            throw invalidCode();
        }

        resetCode.setConsumedAt(now);
        dealer.setPasswordHash(passwordHasher.hash(newPassword));
        dealer.setEmailVerified(true);
        refreshTokenService.revokeAll(dealer.getId());
    }

    /**
     * Creates the uniform error used for every confirmation failure to avoid oracle behavior.
     *
     * @return unauthorized application exception
     */
    private ApplicationException invalidCode() {
        return new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid or expired verification code");
    }
}
