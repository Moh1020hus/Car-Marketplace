package com.souqsayarat.auth.application;

import com.souqsayarat.auth.application.port.GoogleIdentityVerifier;
import com.souqsayarat.dealer.AuthProvider;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoogleAuthService {

    private final DealerRepository dealerRepository;
    private final GoogleIdentityVerifier tokenVerifier;

    /**
     * Creates the Google authentication service with account persistence and token verification ports.
     *
     * @param dealerRepository repository used to find and persist dealers
     * @param tokenVerifier abstraction that verifies Google ID tokens
     */
    public GoogleAuthService(DealerRepository dealerRepository, GoogleIdentityVerifier tokenVerifier) {
        this.dealerRepository = dealerRepository;
        this.tokenVerifier = tokenVerifier;
    }

    /**
     * Finds an existing Google-linked dealer or creates a new Google-backed account.
     *
     * @param idToken Google ID token to verify
     * @return existing or newly persisted dealer
     * @throws ApplicationException when an existing local email requires explicit account linking
     */
    @Transactional
    public Dealer authenticate(String idToken) {
        GoogleIdentity identity = tokenVerifier.verify(idToken);
        Dealer dealer = dealerRepository.findByGoogleSub(identity.subject()).orElse(null);
        if (dealer != null) {
            dealer.setEmailVerified(true);
            return dealer;
        }

        if (dealerRepository.existsByEmailIgnoreCase(identity.email())) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "An account with this email already exists; sign in with your password and link Google");
        }

        dealer = new Dealer();
        dealer.setName(displayName(identity));
        dealer.setEmail(identity.email());
        dealer.setGoogleSub(identity.subject());
        dealer.setAuthProvider(AuthProvider.GOOGLE);
        dealer.setEmailVerified(true);
        return dealerRepository.save(dealer);
    }

    /**
     * Links a Google identity to a dealer after enforcing subject and email uniqueness rules.
     *
     * @param dealerId authenticated dealer identifier
     * @param idToken Google ID token to verify
     * @return dealer with the Google subject attached
     * @throws ApplicationException when the dealer is missing or linking rules are violated
     */
    @Transactional
    public Dealer link(Long dealerId, String idToken) {
        GoogleIdentity identity = tokenVerifier.verify(idToken);
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));

        if (identity.subject().equals(dealer.getGoogleSub())) {
            dealer.setEmailVerified(true);
            return dealer;
        }

        if (dealer.getGoogleSub() != null) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "This account is already linked to another Google account");
        }

        Dealer googleAccount = dealerRepository.findByGoogleSub(identity.subject()).orElse(null);
        if (googleAccount != null && !googleAccount.getId().equals(dealerId)) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "This Google account is already linked to another account");
        }

        if (!dealer.getEmail().equalsIgnoreCase(identity.email())) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "Google email must match the signed-in account email");
        }

        dealer.setGoogleSub(identity.subject());
        dealer.setEmailVerified(true);
        return dealer;
    }

    /**
     * Selects a bounded display name, falling back to the verified email when Google omits one.
     *
     * @param identity verified Google identity
     * @return display name safe for the dealer column length
     */
    private String displayName(GoogleIdentity identity) {
        String name = identity.name();
        if (name == null || name.isBlank()) {
            return identity.email();
        }
        return name.length() <= 200 ? name : name.substring(0, 200);
    }
}
