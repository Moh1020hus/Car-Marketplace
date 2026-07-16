package com.souqsayarat.dealer.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.SubscriptionTier;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class SubscriptionService {

    private final DealerRepository dealerRepository;
    private final Clock clock;

    /**
     * Creates the subscription entitlement service with persistence and a deterministic clock.
     *
     * @param dealerRepository repository used to resolve and update dealers
     * @param clock clock used to evaluate expiry boundaries
     */
    public SubscriptionService(DealerRepository dealerRepository, Clock clock) {
        this.dealerRepository = dealerRepository;
        this.clock = clock;
    }

    /**
     * Answers the tier a dealer is currently entitled to, treating expired paid tiers as FREE.
     *
     * <p>This is the single entitlement authority: quota and feature gates must consult this
     * method instead of reading the stored tier, so entitlement stays correct even before the
     * expiry scheduler downgrades the row.</p>
     *
     * @param dealer dealer whose entitlement is evaluated
     * @return effective subscription tier
     */
    public SubscriptionTier effectiveTier(Dealer dealer) {
        if (dealer.getSubscriptionTier() == SubscriptionTier.FREE) {
            return SubscriptionTier.FREE;
        }
        Instant expiresAt = dealer.getSubscriptionExpiresAt();
        if (expiresAt != null && !expiresAt.isAfter(clock.instant())) {
            return SubscriptionTier.FREE;
        }
        return dealer.getSubscriptionTier();
    }

    /**
     * Sets a dealer's tier and expiry after an administrator confirms a manual payment.
     *
     * <p>Payments are out-of-band (cash, hawala, mobile wallet); this method is the in-band
     * activation step. A paid tier without an expiry is an admin-granted indefinite
     * subscription; FREE never carries an expiry.</p>
     *
     * @param dealerId dealer receiving the subscription change
     * @param tier granted subscription tier
     * @param expiresAt paid-tier expiry, or {@code null} for FREE and indefinite grants
     */
    @Transactional
    public void updateSubscription(Long dealerId, SubscriptionTier tier, Instant expiresAt) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
        if (tier == SubscriptionTier.FREE && expiresAt != null) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "FREE tier cannot carry an expiry");
        }
        if (expiresAt != null && !expiresAt.isAfter(clock.instant())) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Subscription expiry must be in the future");
        }
        dealer.setSubscriptionTier(tier);
        dealer.setSubscriptionExpiresAt(tier == SubscriptionTier.FREE ? null : expiresAt);
    }

    /**
     * Adds boost credits to a dealer after an administrator confirms a manual credit sale.
     *
     * @param dealerId dealer receiving the credits
     * @param credits positive number of credits to add
     */
    @Transactional
    public void grantBoostCredits(Long dealerId, int credits) {
        if (credits < 1) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Credit grant must be at least one");
        }
        Dealer dealer = dealerRepository.findByIdForUpdate(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
        dealer.setBoostCredits(dealer.getBoostCredits() + credits);
    }
}
