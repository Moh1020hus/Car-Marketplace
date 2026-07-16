package com.souqsayarat.auth.application;

import com.souqsayarat.auth.application.port.TokenIssuer;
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
    private final TokenIssuer tokenIssuer;
    private final GoogleAuthService googleAuthService;

    /**
     * Creates the authentication use-case service with persistence and security ports.
     *
     * @param dealerRepository repository used to locate dealer accounts
     * @param passwordHasher abstraction used to verify local passwords
     * @param tokenIssuer abstraction used to issue application access tokens
     * @param googleAuthService service that applies Google account rules
     */
    public AuthService(DealerRepository dealerRepository, PasswordHasher passwordHasher,
                       TokenIssuer tokenIssuer, GoogleAuthService googleAuthService) {
        this.dealerRepository = dealerRepository;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.googleAuthService = googleAuthService;
    }

    /**
     * Authenticates a local account and issues an application token when the password matches.
     *
     * @param email dealer email supplied by the client
     * @param password raw password supplied by the client
     * @return a signed application access token
     * @throws ApplicationException when the account is absent or the password is invalid
     */
    public String login(String email, String password) {
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email)
                .orElseThrow(this::invalidCredentials);

        if (dealer.getPasswordHash() == null
                || !passwordHasher.matches(password, dealer.getPasswordHash())) {
            throw invalidCredentials();
        }
        if (!dealer.isEmailVerified()) {
            throw new ApplicationException(ErrorType.EMAIL_NOT_VERIFIED, "Email verification required");
        }


        return issueToken(dealer);
    }

    /**
     * Authenticates or creates a Google-backed dealer and issues an application token.
     *
     * @param idToken Google ID token received by the client
     * @return the authenticated dealer together with the application token
     */
    public AuthenticatedDealer authenticateWithGoogle(String idToken) {
        Dealer dealer = googleAuthService.authenticate(idToken);
        return new AuthenticatedDealer(dealer, issueToken(dealer));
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
     * Issues an application token containing the supplied dealer identity.
     *
     * @param dealer authenticated dealer
     * @return generated application token
     */
    private String issueToken(Dealer dealer) {
        return tokenIssuer.generateToken(dealer.getId(), dealer.getEmail());
    }

    /**
     * Creates the uniform authentication error used to avoid exposing which credential failed.
     *
     * @return unauthorized application exception
     */
    private ApplicationException invalidCredentials() {
        return new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid credentials");
    }

    public record AuthenticatedDealer(Dealer dealer, String token) {
    }
}
