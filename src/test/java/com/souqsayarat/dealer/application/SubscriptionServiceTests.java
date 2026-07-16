package com.souqsayarat.dealer.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.SubscriptionTier;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import com.souqsayarat.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubscriptionServiceTests {

    private static final Instant NOW = Instant.parse("2026-07-16T12:00:00Z");

    private DealerRepository dealerRepository;
    private MutableClock clock;
    private SubscriptionService service;

    /**
     * Creates the service under test with a mocked repository and a mutable clock.
     */
    @BeforeEach
    void setUp() {
        dealerRepository = mock(DealerRepository.class);
        clock = new MutableClock(NOW);
        service = new SubscriptionService(dealerRepository, clock);
    }

    /**
     * Verifies an unexpired paid tier is honored as-is.
     */
    @Test
    void honorsUnexpiredPaidTier() {
        Dealer dealer = dealer(SubscriptionTier.PREMIUM, NOW.plus(Duration.ofDays(30)));

        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.PREMIUM);
    }

    /**
     * Verifies a paid tier past its expiry is treated as FREE before the scheduler runs.
     */
    @Test
    void treatsExpiredPaidTierAsFree() {
        Dealer dealer = dealer(SubscriptionTier.BASIC, NOW.minusSeconds(1));

        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.FREE);
    }

    /**
     * Verifies a paid tier expiring exactly now is already expired.
     */
    @Test
    void treatsExpiryAtCurrentInstantAsExpired() {
        Dealer dealer = dealer(SubscriptionTier.BASIC, NOW);

        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.FREE);
    }

    /**
     * Verifies entitlement flips to FREE once the clock passes a previously valid expiry.
     */
    @Test
    void entitlementFollowsTheClockAcrossTheExpiryBoundary() {
        Dealer dealer = dealer(SubscriptionTier.PREMIUM, NOW.plus(Duration.ofMinutes(5)));

        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.PREMIUM);
        clock.advance(Duration.ofMinutes(5));
        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.FREE);
    }

    /**
     * Verifies a paid tier without an expiry is an indefinite grant.
     */
    @Test
    void honorsIndefinitePaidTierWithoutExpiry() {
        Dealer dealer = dealer(SubscriptionTier.PREMIUM, null);

        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.PREMIUM);
    }

    /**
     * Verifies the FREE tier never consults the expiry column.
     */
    @Test
    void freeTierIsAlwaysFree() {
        Dealer dealer = dealer(SubscriptionTier.FREE, null);

        assertThat(service.effectiveTier(dealer)).isEqualTo(SubscriptionTier.FREE);
    }

    /**
     * Verifies an admin grant stores the tier and expiry on the dealer.
     */
    @Test
    void updateStoresTierAndExpiry() {
        Dealer dealer = dealer(SubscriptionTier.FREE, null);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        Instant expiry = NOW.plus(Duration.ofDays(30));

        service.updateSubscription(7L, SubscriptionTier.BASIC, expiry);

        assertThat(dealer.getSubscriptionTier()).isEqualTo(SubscriptionTier.BASIC);
        assertThat(dealer.getSubscriptionExpiresAt()).isEqualTo(expiry);
    }

    /**
     * Verifies downgrading to FREE clears any stored expiry.
     */
    @Test
    void updateToFreeClearsExpiry() {
        Dealer dealer = dealer(SubscriptionTier.PREMIUM, NOW.plus(Duration.ofDays(10)));
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        service.updateSubscription(7L, SubscriptionTier.FREE, null);

        assertThat(dealer.getSubscriptionTier()).isEqualTo(SubscriptionTier.FREE);
        assertThat(dealer.getSubscriptionExpiresAt()).isNull();
    }

    /**
     * Verifies FREE grants cannot carry an expiry timestamp.
     */
    @Test
    void rejectsFreeTierWithExpiry() {
        Dealer dealer = dealer(SubscriptionTier.FREE, null);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.updateSubscription(7L, SubscriptionTier.FREE, NOW.plusSeconds(60)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.BAD_REQUEST));
    }

    /**
     * Verifies paid grants cannot start already expired.
     */
    @Test
    void rejectsPaidTierWithPastExpiry() {
        Dealer dealer = dealer(SubscriptionTier.FREE, null);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.updateSubscription(7L, SubscriptionTier.BASIC, NOW.minusSeconds(1)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.BAD_REQUEST));
    }

    /**
     * Verifies grants against unknown dealers fail with a not-found error.
     */
    @Test
    void rejectsUnknownDealer() {
        when(dealerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateSubscription(99L, SubscriptionTier.BASIC, NOW.plusSeconds(60)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.NOT_FOUND));
    }

    /**
     * Creates a dealer stub with a subscription state.
     *
     * @param tier stored subscription tier
     * @param expiresAt stored expiry timestamp
     * @return dealer stub
     */
    private Dealer dealer(SubscriptionTier tier, Instant expiresAt) {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setSubscriptionTier(tier);
        dealer.setSubscriptionExpiresAt(expiresAt);
        return dealer;
    }
}
