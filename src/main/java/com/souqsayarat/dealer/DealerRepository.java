package com.souqsayarat.dealer;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface DealerRepository extends JpaRepository<Dealer, Long> {

    /**
     * Locks a dealer row while enforcing subscription-backed listing quotas.
     *
     * @param dealerId dealer identifier
     * @return locked dealer when present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Dealer d WHERE d.id = :dealerId")
    Optional<Dealer> findByIdForUpdate(@Param("dealerId") Long dealerId);

    /**
     * Finds a dealer by email without case sensitivity.
     *
     * @param email email to search for
     * @return matching dealer when present
     */
    Optional<Dealer> findByEmailIgnoreCase(String email);

    /**
     * Finds the dealer linked to a stable Google subject identifier.
     *
     * @param googleSub Google subject identifier
     * @return linked dealer when present
     */
    Optional<Dealer> findByGoogleSub(String googleSub);

    /**
     * Checks whether an email is already registered without case sensitivity.
     *
     * @param email email to check
     * @return {@code true} when an account already uses the email
     */
    boolean existsByEmailIgnoreCase(String email);

    /**
     * Downgrades paid subscriptions whose expiry timestamp has passed.
     *
     * @param free tier applied to expired rows
     * @return number of downgraded dealers
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Dealer d SET d.subscriptionTier = :free, d.subscriptionExpiresAt = null, "
            + "d.version = d.version + 1 "
            + "WHERE d.subscriptionTier <> :free AND d.subscriptionExpiresAt < CURRENT_TIMESTAMP")
    int downgradeExpiredSubscriptions(@Param("free") SubscriptionTier free);

    /**
     * Applies one monthly boost-credit grant to unexpired dealers of a paid tier.
     *
     * <p>Rows granted after the cutoff are skipped, so repeated scheduler runs within a
     * 30-day window never double-grant.</p>
     *
     * @param tier paid tier receiving the grant
     * @param credits credits added per dealer
     * @param cutoff most recent grant timestamp that still allows a new grant
     * @return number of granted dealers
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Dealer d SET d.boostCredits = d.boostCredits + :credits, "
            + "d.boostCreditsGrantedAt = CURRENT_TIMESTAMP, d.version = d.version + 1 "
            + "WHERE d.subscriptionTier = :tier "
            + "AND (d.boostCreditsGrantedAt IS NULL OR d.boostCreditsGrantedAt < :cutoff) "
            + "AND (d.subscriptionExpiresAt IS NULL OR d.subscriptionExpiresAt > CURRENT_TIMESTAMP)")
    int grantMonthlyBoostCredits(@Param("tier") SubscriptionTier tier,
                                 @Param("credits") int credits,
                                 @Param("cutoff") Instant cutoff);
}
