package com.souqsayarat.dealer.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.dealer.SubscriptionTier;

import java.time.Instant;

public record DealerResponse(
        Long id,
        String name,
        String email,
        String phone,
        String city,
        SubscriptionTier subscriptionTier,
        Instant subscriptionExpiresAt,
        int boostCredits,
        DealerRole role,
        boolean emailVerified,
        boolean hasPassword,
        Instant createdAt
) {
    /**
     * Maps a dealer entity to the private HTTP response representation.
     *
     * <p>{@code hasPassword} lets the client choose password versus Google re-authentication
     * (for example when deleting the account) without exposing the stored hash.</p>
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
                dealer.getSubscriptionExpiresAt(),
                dealer.getBoostCredits(),
                dealer.getRole(),
                dealer.isEmailVerified(),
                dealer.getPasswordHash() != null,
                dealer.getCreatedAt()
        );
    }
}
