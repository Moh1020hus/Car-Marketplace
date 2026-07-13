package com.souqsayarat.dealer;

public enum SubscriptionTier {
    FREE(5),
    BASIC(30),
    PREMIUM(Integer.MAX_VALUE);

    private final int maxActiveListings;

    SubscriptionTier(int maxActiveListings) {
        this.maxActiveListings = maxActiveListings;
    }

    public int maxActiveListings() {
        return maxActiveListings;
    }
}
