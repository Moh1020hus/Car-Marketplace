package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import com.souqsayarat.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoostPolicyTests {

    private static final Instant NOW = Instant.parse("2026-07-16T12:00:00Z");

    private MutableClock clock;
    private BoostPolicy policy;

    /**
     * Creates the policy under test with a mutable clock.
     */
    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW);
        policy = new BoostPolicy(clock);
    }

    /**
     * Verifies an active unboosted listing with an available credit is boostable.
     */
    @Test
    void allowsActiveUnboostedListingWithCredit() {
        assertThatCode(() -> policy.ensureBoostable(dealer(1), listing(ListingStatus.ACTIVE, false, null)))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies non-active listings cannot be boosted.
     */
    @Test
    void rejectsNonActiveListing() {
        assertThatThrownBy(() -> policy.ensureBoostable(dealer(1), listing(ListingStatus.SOLD, false, null)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.CONFLICT));
    }

    /**
     * Verifies a listing with an unexpired boost cannot be boosted again.
     */
    @Test
    void rejectsCurrentlyBoostedListing() {
        Listing listing = listing(ListingStatus.ACTIVE, true, NOW.plus(Duration.ofDays(3)));

        assertThatThrownBy(() -> policy.ensureBoostable(dealer(1), listing))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.CONFLICT));
    }

    /**
     * Verifies a stale boost flag whose expiry passed does not block a new boost.
     */
    @Test
    void allowsReboostAfterStaleBoostExpiry() {
        Listing listing = listing(ListingStatus.ACTIVE, true, NOW.minusSeconds(1));

        assertThatCode(() -> policy.ensureBoostable(dealer(1), listing))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies a boost blocked now becomes allowed once the boost window lapses.
     */
    @Test
    void boostabilityFollowsTheClock() {
        Listing listing = listing(ListingStatus.ACTIVE, true, NOW.plus(Duration.ofMinutes(1)));

        assertThatThrownBy(() -> policy.ensureBoostable(dealer(1), listing))
                .isInstanceOf(ApplicationException.class);
        clock.advance(Duration.ofMinutes(1));
        assertThatCode(() -> policy.ensureBoostable(dealer(1), listing))
                .doesNotThrowAnyException();
    }

    /**
     * Verifies exhausted credits produce the payment-required error.
     */
    @Test
    void rejectsBoostWithoutCredits() {
        assertThatThrownBy(() -> policy.ensureBoostable(dealer(0), listing(ListingStatus.ACTIVE, false, null)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.PAYMENT_REQUIRED));
    }

    /**
     * Creates a dealer stub with a boost-credit balance.
     *
     * @param credits available boost credits
     * @return dealer stub
     */
    private Dealer dealer(int credits) {
        Dealer dealer = new Dealer();
        dealer.setBoostCredits(credits);
        return dealer;
    }

    /**
     * Creates a listing stub in a boost-relevant state.
     *
     * @param status listing status
     * @param boosted stored boost flag
     * @param boostedUntil stored boost expiry
     * @return listing stub
     */
    private Listing listing(ListingStatus status, boolean boosted, Instant boostedUntil) {
        Listing listing = new Listing();
        listing.setStatus(status);
        listing.setBoosted(boosted);
        listing.setBoostedUntil(boostedUntil);
        return listing;
    }
}
