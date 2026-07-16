package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class DealerModerationService {

    private final DealerRepository dealerRepository;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    /**
     * Creates the dealer moderation service with persistence, session, and time dependencies.
     *
     * @param dealerRepository repository used to resolve and update dealer accounts
     * @param refreshTokenService service used to terminate sessions when an account is banned
     * @param clock clock used to timestamp bans
     */
    public DealerModerationService(DealerRepository dealerRepository,
                                   RefreshTokenService refreshTokenService,
                                   Clock clock) {
        this.dealerRepository = dealerRepository;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
    }

    /**
     * Suspends a dealer account immediately and revokes every refresh-token session.
     *
     * @param dealerId dealer account to suspend
     * @return suspended dealer
     * @throws ApplicationException when the dealer is missing or is an administrator
     */
    @Transactional
    public Dealer ban(Long dealerId) {
        Dealer dealer = findDealer(dealerId);
        if (dealer.getRole() == DealerRole.ADMIN) {
            throw new ApplicationException(ErrorType.FORBIDDEN, "Admin accounts cannot be banned");
        }
        if (dealer.getBannedAt() == null) {
            dealer.setBannedAt(clock.instant());
        }
        refreshTokenService.revokeAll(dealerId);
        return dealer;
    }

    /**
     * Restores a suspended dealer account without creating a new session.
     *
     * @param dealerId dealer account to restore
     * @return restored dealer
     */
    @Transactional
    public Dealer unban(Long dealerId) {
        Dealer dealer = findDealer(dealerId);
        dealer.setBannedAt(null);
        return dealer;
    }

    /**
     * Idempotently promotes an existing account configured as the bootstrap administrator.
     *
     * @param email configured administrator email
     * @return promoted administrator account
     * @throws ApplicationException when the configured account does not exist
     */
    @Transactional
    public Dealer promoteAdminByEmail(String email) {
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApplicationException(
                        ErrorType.NOT_FOUND, "Admin bootstrap account not found"));
        dealer.setRole(DealerRole.ADMIN);
        dealer.setBannedAt(null);
        return dealer;
    }

    /**
     * Resolves a moderated dealer or raises the shared not-found error.
     *
     * @param dealerId dealer identifier
     * @return persisted dealer
     */
    private Dealer findDealer(Long dealerId) {
        return dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
    }
}
