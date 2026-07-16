package com.souqsayarat.listing.infrastructure.scheduling;

import com.souqsayarat.listing.ListingRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BoostExpiryScheduler {

    private final ListingRepository listingRepository;

    /**
     * Creates the scheduler with access to the bulk boost-expiration update.
     *
     * @param listingRepository listing repository
     */
    public BoostExpiryScheduler(ListingRepository listingRepository) {
        this.listingRepository = listingRepository;
    }

    /**
     * Periodically removes boost flags after their configured expiration timestamps.
     */
    @Scheduled(fixedRateString = "${listing.boost.expiry-check-interval-ms:60000}")
    @Transactional
    void expireStaleBoosts() {
        listingRepository.expireStaleBoosts();
    }
}
