package com.souqsayarat.dealer.infrastructure.scheduling;

import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.SubscriptionTier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SubscriptionExpiryScheduler {

    private final DealerRepository dealerRepository;

    /**
     * Creates the scheduler with access to the bulk subscription-downgrade update.
     *
     * @param dealerRepository dealer repository
     */
    public SubscriptionExpiryScheduler(DealerRepository dealerRepository) {
        this.dealerRepository = dealerRepository;
    }

    /**
     * Periodically downgrades paid subscriptions after their expiry timestamps pass.
     *
     * <p>Entitlement checks already treat expired tiers as FREE via
     * {@code SubscriptionService.effectiveTier}; this job keeps the stored column honest
     * for profile responses and reporting.</p>
     */
    @Scheduled(fixedRateString = "${dealer.subscription.expiry-check-interval-ms:60000}")
    @Transactional
    void downgradeExpiredSubscriptions() {
        dealerRepository.downgradeExpiredSubscriptions(SubscriptionTier.FREE);
    }
}
