package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.GoogleIdentity;
import com.souqsayarat.auth.application.port.GoogleIdentityVerifier;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.application.ListingCommandService;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountDeletionService {

    private final DealerRepository dealerRepository;
    private final PasswordHasher passwordHasher;
    private final GoogleIdentityVerifier googleIdentityVerifier;
    private final ListingCommandService listingCommandService;
    private final EntityManager entityManager;

    /**
     * Creates the account-deletion use case with re-authentication and cleanup dependencies.
     *
     * @param dealerRepository repository used to load and delete the account
     * @param passwordHasher abstraction used to verify local passwords
     * @param googleIdentityVerifier abstraction used to verify Google re-authentication
     * @param listingCommandService listing service removing listings with storage cleanup
     * @param entityManager entity manager used to detach stale references before cascade deletion
     */
    public AccountDeletionService(DealerRepository dealerRepository,
                                  PasswordHasher passwordHasher,
                                  GoogleIdentityVerifier googleIdentityVerifier,
                                  ListingCommandService listingCommandService,
                                  EntityManager entityManager) {
        this.dealerRepository = dealerRepository;
        this.passwordHasher = passwordHasher;
        this.googleIdentityVerifier = googleIdentityVerifier;
        this.listingCommandService = listingCommandService;
        this.entityManager = entityManager;
    }

    /**
     * Permanently deletes the authenticated account after fresh proof of ownership.
     *
     * <p>Local accounts re-authenticate with their password; Google-only accounts present a
     * fresh Google ID token whose subject must match the stored account link. Listings are
     * removed first so stored images are cleaned up after commit; the dealer row deletion
     * then cascades saved listings, conversations, messages, search history, verification
     * codes, and refresh tokens at the database level.</p>
     *
     * @param dealerId authenticated dealer identifier
     * @param password current password for local accounts, otherwise {@code null}
     * @param googleIdToken fresh Google ID token for Google-only accounts, otherwise {@code null}
     * @throws ApplicationException when the account is missing or re-authentication fails
     */
    @Transactional
    public void deleteAccount(Long dealerId, String password, String googleIdToken) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));

        reauthenticate(dealer, password, googleIdToken);

        // Detach every managed entity first. Dependent rows (verification codes, refresh
        // tokens, conversations, saved listings, search history) are removed by database
        // ON DELETE CASCADE; a stale in-session reference to the deleted dealer would
        // otherwise fail the flush, so the graph is deleted with a clean persistence context.
        entityManager.flush();
        entityManager.clear();

        listingCommandService.deleteAllForDealer(dealerId);
        dealerRepository.delete(dealerRepository.getReferenceById(dealerId));
    }

    /**
     * Requires fresh proof of account ownership matching the account's credential type.
     *
     * @param dealer account being deleted
     * @param password presented password, possibly {@code null}
     * @param googleIdToken presented Google ID token, possibly {@code null}
     */
    private void reauthenticate(Dealer dealer, String password, String googleIdToken) {
        if (dealer.getPasswordHash() != null) {
            if (password == null || !passwordHasher.matches(password, dealer.getPasswordHash())) {
                throw invalidCredentials();
            }
            return;
        }

        if (googleIdToken == null || googleIdToken.isBlank()) {
            throw invalidCredentials();
        }
        GoogleIdentity identity = googleIdentityVerifier.verify(googleIdToken);
        if (!identity.subject().equals(dealer.getGoogleSub())) {
            throw invalidCredentials();
        }
    }

    /**
     * Creates the uniform re-authentication error used for every ownership-check failure.
     *
     * @return unauthorized application exception
     */
    private ApplicationException invalidCredentials() {
        return new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid credentials");
    }
}
