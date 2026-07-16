package com.souqsayarat.dealer.infrastructure.scheduling;

import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.SubscriptionTier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public class SubscriptionExpiryScheduler {

    private static final Duration GRANT_WINDOW = Duration.ofDays(30);

    private final DealerRepository dealerRepository;
    private final Clock clock;

    /**
     * Creates the scheduler with access to the bulk subscription updates and a clock.
     *
     * @param dealerRepository dealer repository
     * @param clock clock used to compute the monthly grant cutoff
     */
    public SubscriptionExpiryScheduler(DealerRepository dealerRepository, Clock clock) {
        this.dealerRepository = dealerRepository;
        this.clock = clock;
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

    /**
     * Periodically applies each paid tier's monthly boost-credit grant to unexpired dealers.
     *
     * <p>The repository update skips rows granted within the last thirty days, so the
     * check interval only controls grant latency, never grant frequency.</p>
     */
    @Scheduled(fixedRateString = "${dealer.subscription.boost-grant-check-interval-ms:3600000}")
    @Transactional
    void grantMonthlyBoostCredits() {
        Instant cutoff = clock.instant().minus(GRANT_WINDOW);
        for (SubscriptionTier tier : SubscriptionTier.values()) {
            if (tier.monthlyBoostCredits() > 0) {
                dealerRepository.grantMonthlyBoostCredits(tier, tier.monthlyBoostCredits(), cutoff);
            }
        }
    }
}
