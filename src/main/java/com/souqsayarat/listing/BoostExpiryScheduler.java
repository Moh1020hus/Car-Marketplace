package com.souqsayarat.listing;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BoostExpiryScheduler {

    private final ListingRepository listingRepository;

    public BoostExpiryScheduler(ListingRepository listingRepository) {
        this.listingRepository = listingRepository;
    }

    @Scheduled(fixedRateString = "${listing.boost.expiry-check-interval-ms:60000}")
    @Transactional
    void expireStaleBoosts() {
        listingRepository.expireStaleBoosts();
    }
}
