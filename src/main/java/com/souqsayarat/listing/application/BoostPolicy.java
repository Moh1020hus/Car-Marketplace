package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
public class BoostPolicy {

    private final Clock clock;

    /**
     * Creates the boost policy with a deterministic clock for stale-boost evaluation.
     *
     * @param clock clock used to compare boost expiry timestamps
     */
    public BoostPolicy(Clock clock) {
        this.clock = clock;
    }

    /**
     * Enforces the pure domain rules that allow a boost: the listing is active, not
     * currently boosted, and the owner holds at least one boost credit.
     *
     * @param dealer listing owner whose credit balance is checked
     * @param listing listing being boosted
     */
    public void ensureBoostable(Dealer dealer, Listing listing) {
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "Cannot boost a listing with status %s".formatted(listing.getStatus()));
        }
        if (isCurrentlyBoosted(listing)) {
            throw new ApplicationException(ErrorType.CONFLICT, "Listing is already boosted");
        }
        if (dealer.getBoostCredits() < 1) {
            throw new ApplicationException(ErrorType.PAYMENT_REQUIRED,
                    "No boost credits available. Upgrade your subscription or purchase credits.");
        }
    }

    /**
     * Reports whether a listing's boost is still in effect, treating a stale flag whose
     * expiry has passed as not boosted even before the scheduler clears it.
     *
     * @param listing listing being evaluated
     * @return {@code true} when an unexpired boost is active
     */
    private boolean isCurrentlyBoosted(Listing listing) {
        if (!listing.isBoosted()) {
            return false;
        }
        Instant boostedUntil = listing.getBoostedUntil();
        return boostedUntil == null || boostedUntil.isAfter(clock.instant());
    }
}
