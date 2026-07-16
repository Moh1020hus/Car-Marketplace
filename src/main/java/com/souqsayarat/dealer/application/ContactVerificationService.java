package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.PasswordResetCode;
import com.souqsayarat.auth.PasswordResetCodeRepository;
import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.auth.application.RefreshTokenService.IssuedTokens;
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
public class ContactVerificationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContactVerificationService.class);
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 5;

    private final DealerRepository dealerRepository;
    private final PasswordResetCodeRepository verificationCodeRepository;
    private final PasswordHasher passwordHasher;
    private final CodeGenerator codeGenerator;
    private final VerificationCodeSender codeSender;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    /**
     * Creates the email-verification use case with persistence, security, and delivery ports.
     *
     * @param dealerRepository repository used to resolve accounts by email
     * @param verificationCodeRepository repository used to persist one-time codes
     * @param passwordHasher abstraction used to hash and compare verification codes
     * @param codeGenerator abstraction producing unpredictable one-time codes
     * @param codeSender abstraction delivering the code to the account email
     * @param refreshTokenService service starting the first session after verification
     * @param clock clock used for expiry decisions
     */
    public ContactVerificationService(DealerRepository dealerRepository,
                                      PasswordResetCodeRepository verificationCodeRepository,
                                      PasswordHasher passwordHasher,
                                      CodeGenerator codeGenerator,
                                      VerificationCodeSender codeSender,
                                      RefreshTokenService refreshTokenService,
                                      Clock clock) {
        this.dealerRepository = dealerRepository;
        this.verificationCodeRepository = verificationCodeRepository;
        this.passwordHasher = passwordHasher;
        this.codeGenerator = codeGenerator;
        this.codeSender = codeSender;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
    }

    /**
     * Generates and delivers the first verification code for a newly registered local account.
     *
     * @param dealer newly persisted local dealer
     */
    @Transactional
    public void startEmailVerification(Dealer dealer) {
        issueCode(dealer);
    }

    /**
     * Resends a fresh code without revealing whether the supplied email exists.
     *
     * @param email address the caller claims to own
     */
    @Transactional
    public void requestEmailVerification(String email) {
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElse(null);
        if (!requiresVerification(dealer)) {
            LOGGER.info("Ignoring email-verification request for unknown, verified, or password-less account");
            return;
        }

        issueCode(dealer);
    }

    /**
     * Verifies a local email address and starts the account's first session.
     *
     * <p>All confirmation failures use one response. Failed-attempt updates remain committed
     * so a caller cannot retry a code indefinitely.</p>
     *
     * @param email local account email
     * @param code one-time code delivered to that email
     * @return access and refresh token pair after successful verification
     * @throws ApplicationException when the account or code is invalid, expired, or exhausted
     */
    @Transactional(noRollbackFor = ApplicationException.class)
    public IssuedTokens confirmEmailVerification(String email, String code) {
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email)
                .filter(this::requiresVerification)
                .orElseThrow(this::invalidCode);

        PasswordResetCode verificationCode = verificationCodeRepository
                .findTopByDealerIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                        dealer.getId(), VerificationPurpose.EMAIL_VERIFICATION)
                .orElseThrow(this::invalidCode);

        Instant now = clock.instant();
        if (!verificationCode.getExpiresAt().isAfter(now)
                || verificationCode.getAttempts() >= MAX_ATTEMPTS) {
            throw invalidCode();
        }

        verificationCode.setAttempts(verificationCode.getAttempts() + 1);
        if (!passwordHasher.matches(code, verificationCode.getCodeHash())) {
            throw invalidCode();
        }

        verificationCode.setConsumedAt(now);
        dealer.setEmailVerified(true);
        return refreshTokenService.issue(dealer);
    }

    /**
     * Invalidates previous codes, persists a hashed replacement, and delivers its plaintext once.
     *
     * @param dealer local account receiving the code
     */
    private void issueCode(Dealer dealer) {
        verificationCodeRepository.deleteByDealerIdAndPurpose(
                dealer.getId(), VerificationPurpose.EMAIL_VERIFICATION);

        String code = codeGenerator.generate();
        PasswordResetCode verificationCode = new PasswordResetCode();
        verificationCode.setDealer(dealer);
        verificationCode.setCodeHash(passwordHasher.hash(code));
        verificationCode.setPurpose(VerificationPurpose.EMAIL_VERIFICATION);
        verificationCode.setExpiresAt(clock.instant().plus(CODE_LIFETIME));
        verificationCodeRepository.save(verificationCode);
        codeSender.send(dealer.getEmail(), code, VerificationPurpose.EMAIL_VERIFICATION);
    }

    /**
     * Identifies unverified accounts that have a local password.
     *
     * @param dealer account candidate, possibly absent
     * @return whether the account still needs email verification
     */
    private boolean requiresVerification(Dealer dealer) {
        return dealer != null && dealer.getPasswordHash() != null && !dealer.isEmailVerified();
    }

    /**
     * Creates the uniform confirmation error used to prevent account and code probing.
     *
     * @return unauthorized application exception
     */
    private ApplicationException invalidCode() {
        return new ApplicationException(
                ErrorType.UNAUTHORIZED,
                "Invalid or expired verification code"
        );
    }
}
