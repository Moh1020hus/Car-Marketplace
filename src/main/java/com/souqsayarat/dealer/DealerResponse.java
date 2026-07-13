package com.souqsayarat.dealer;

import java.time.Instant;

public record DealerResponse(
        Long id,
        String name,
        String email,
        String phone,
        String city,
        SubscriptionTier subscriptionTier,
        Instant createdAt
) {
    static DealerResponse from(Dealer dealer) {
        return new DealerResponse(
                dealer.getId(),
                dealer.getName(),
                dealer.getEmail(),
                dealer.getPhone(),
                dealer.getCity(),
                dealer.getSubscriptionTier(),
                dealer.getCreatedAt()
        );
    }
}
