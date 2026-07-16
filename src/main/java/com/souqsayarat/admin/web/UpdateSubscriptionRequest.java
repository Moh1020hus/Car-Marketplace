package com.souqsayarat.admin.web;

import com.souqsayarat.dealer.SubscriptionTier;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record UpdateSubscriptionRequest(
        @NotNull SubscriptionTier tier,
        Instant expiresAt
) {
}
