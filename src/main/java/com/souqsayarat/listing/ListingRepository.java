package com.souqsayarat.listing;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long>, JpaSpecificationExecutor<Listing> {

    /**
     * Loads every listing owned by a dealer regardless of status, e.g. for account deletion.
     *
     * @param dealerId owner dealer identifier
     * @return all listings of the dealer
     */
    List<Listing> findAllByDealerId(Long dealerId);

    /**
     * Locks one listing while enforcing image-count and ownership-sensitive mutations.
     *
     * @param listingId listing identifier
     * @return locked listing when present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Listing l JOIN FETCH l.dealer WHERE l.id = :listingId")
    Optional<Listing> findByIdForUpdate(@Param("listingId") Long listingId);

    /**
     * Counts listings owned by a dealer in the supplied lifecycle status.
     *
     * @param dealerId owner dealer identifier
     * @param status listing status to count
     * @return matching listing count
     */
    long countByDealerIdAndStatus(Long dealerId, ListingStatus status);

    /**
     * Loads a dealer's listings with boosted entries first and newest entries next.
     *
     * @param dealerId owner dealer identifier
     * @param pageable pagination settings
     * @return ordered page of listings
     */
    Page<Listing> findByDealerIdOrderByBoostedDescCreatedAtDesc(Long dealerId, Pageable pageable);

    /**
     * Clears boost flags whose expiration timestamp has passed.
     *
     * @return number of updated listings
     */
    @Modifying
    @Query("UPDATE Listing l SET l.boosted = false, l.version = l.version + 1 "
            + "WHERE l.boosted = true AND l.boostedUntil < CURRENT_TIMESTAMP")
    int expireStaleBoosts();
}
