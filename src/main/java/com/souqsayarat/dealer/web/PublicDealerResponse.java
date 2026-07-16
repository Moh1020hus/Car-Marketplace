package com.souqsayarat.dealer.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.SubscriptionTier;

import java.time.Instant;

public record PublicDealerResponse(
        Long id,
        String name,
        String city,
        SubscriptionTier subscriptionTier,
        Instant createdAt
) {

    /**
     * Maps a dealer to the marketplace-safe public profile representation.
     *
     * @param dealer persisted dealer account
     * @return public dealer profile without private contact or authentication fields
     */
    public static PublicDealerResponse from(Dealer dealer) {
        return new PublicDealerResponse(
                dealer.getId(),
                dealer.getName(),
                dealer.getCity(),
                dealer.getSubscriptionTier(),
                dealer.getCreatedAt()
        );
    }
}
