package com.souqsayarat.dealer;

public enum SubscriptionTier {
    FREE(5, 0),
    BASIC(30, 2),
    PREMIUM(Integer.MAX_VALUE, 10);

    private final int maxActiveListings;
    private final int monthlyBoostCredits;

    /**
     * Associates a subscription tier with its active-listing allowance and monthly boost grant.
     *
     * @param maxActiveListings maximum simultaneous active listings
     * @param monthlyBoostCredits boost credits granted each 30-day window
     */
    SubscriptionTier(int maxActiveListings, int monthlyBoostCredits) {
        this.maxActiveListings = maxActiveListings;
        this.monthlyBoostCredits = monthlyBoostCredits;
    }

    /**
     * Returns the maximum active listings permitted by this tier.
     *
     * @return active-listing limit
     */
    public int maxActiveListings() {
        return maxActiveListings;
    }

    /**
     * Returns the boost credits granted to this tier each 30-day window.
     *
     * @return monthly boost-credit grant
     */
    public int monthlyBoostCredits() {
        return monthlyBoostCredits;
    }
}
