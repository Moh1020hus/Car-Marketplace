package com.souqsayarat.dealer.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.SubscriptionTier;

import java.time.Instant;

public record DealerResponse(
        Long id,
        String name,
        String email,
        String phone,
        String city,
        SubscriptionTier subscriptionTier,
        boolean emailVerified,
        Instant createdAt
) {
    /**
     * Maps a dealer entity to the public HTTP response representation.
     *
     * @param dealer dealer entity
     * @return serialized dealer response
     */
    public static DealerResponse from(Dealer dealer) {
        return new DealerResponse(
                dealer.getId(),
                dealer.getName(),
                dealer.getEmail(),
                dealer.getPhone(),
                dealer.getCity(),
                dealer.getSubscriptionTier(),
                dealer.isEmailVerified(),
                dealer.getCreatedAt()
        );
    }
}
