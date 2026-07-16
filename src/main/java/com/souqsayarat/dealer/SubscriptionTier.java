package com.souqsayarat.dealer;

public enum SubscriptionTier {
    FREE(5),
    BASIC(30),
    PREMIUM(Integer.MAX_VALUE);

    private final int maxActiveListings;

    /**
     * Associates a subscription tier with its active-listing allowance.
     *
     * @param maxActiveListings maximum simultaneous active listings
     */
    SubscriptionTier(int maxActiveListings) {
        this.maxActiveListings = maxActiveListings;
    }

    /**
     * Returns the maximum active listings permitted by this tier.
     *
     * @return active-listing limit
     */
    public int maxActiveListings() {
        return maxActiveListings;
    }
}
