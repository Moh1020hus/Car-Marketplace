package com.souqsayarat.auth.application;

import com.souqsayarat.auth.application.RefreshTokenService.IssuedTokens;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final DealerRepository dealerRepository;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenService refreshTokenService;
    private final GoogleAuthService googleAuthService;
    private final LoginAttemptService loginAttemptService;

    /**
     * Creates the authentication use-case service with persistence and security ports.
     *
     * @param dealerRepository repository used to locate dealer accounts
     * @param passwordHasher abstraction used to verify local passwords
     * @param refreshTokenService service issuing access and refresh token pairs
     * @param googleAuthService service that applies Google account rules
     * @param loginAttemptService account-keyed brake for repeated password failures
     */
    public AuthService(DealerRepository dealerRepository, PasswordHasher passwordHasher,
                       RefreshTokenService refreshTokenService, GoogleAuthService googleAuthService,
                       LoginAttemptService loginAttemptService) {
        this.dealerRepository = dealerRepository;
        this.passwordHasher = passwordHasher;
        this.refreshTokenService = refreshTokenService;
        this.googleAuthService = googleAuthService;
        this.loginAttemptService = loginAttemptService;
    }

    /**
     * Authenticates a local account and starts a session when the password matches.
     *
     * @param email dealer email supplied by the client
     * @param password raw password supplied by the client
     * @return access and refresh token pair
     * @throws ApplicationException when the account is absent, the password is invalid,
     *         or the email is not verified yet
     */
    public IssuedTokens login(String email, String password) {
        if (!loginAttemptService.isAllowed(email)) {
            throw invalidCredentials();
        }

        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElse(null);
        if (dealer == null || dealer.getPasswordHash() == null
                || !passwordHasher.matches(password, dealer.getPasswordHash())) {
            loginAttemptService.recordFailure(email);
            throw invalidCredentials();
        }
        requireActiveAccount(dealer);
        if (!dealer.isEmailVerified()) {
            throw new ApplicationException(ErrorType.EMAIL_NOT_VERIFIED, "Email verification required");
        }

        IssuedTokens tokens = refreshTokenService.issue(dealer);
        loginAttemptService.recordSuccess(email);
        return tokens;
    }

    /**
     * Authenticates or creates a Google-backed dealer and starts a session.
     *
     * @param idToken Google ID token received by the client
     * @return the authenticated dealer together with its token pair
     */
    public AuthenticatedDealer authenticateWithGoogle(String idToken) {
        Dealer dealer = googleAuthService.authenticate(idToken);
        requireActiveAccount(dealer);
        return new AuthenticatedDealer(dealer, refreshTokenService.issue(dealer));
    }

    /**
     * Links a verified Google identity to an already authenticated local dealer account.
     *
     * @param dealerId authenticated dealer identifier
     * @param idToken Google ID token proving ownership of the Google identity
     * @return the updated dealer account
     */
    public Dealer linkGoogle(Long dealerId, String idToken) {
        return googleAuthService.link(dealerId, idToken);
    }

    /**
     * Rejects suspended accounts without exposing their moderation state to login callers.
     *
     * @param dealer authenticated credential owner
     */
    private void requireActiveAccount(Dealer dealer) {
        if (dealer.getBannedAt() != null) {
            throw invalidCredentials();
        }
    }

    /**
     * Creates the uniform authentication error used to avoid exposing which credential failed.
     *
     * @return unauthorized application exception
     */
    private ApplicationException invalidCredentials() {
        return new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid credentials");
    }

    public record AuthenticatedDealer(Dealer dealer, IssuedTokens tokens) {
    }
}
