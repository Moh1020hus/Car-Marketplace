package com.souqsayarat.saved;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SavedListingRepository extends JpaRepository<SavedListing, Long> {

    /**
     * Finds a saved relationship by dealer and listing.
     *
     * @param dealerId dealer identifier
     * @param listingId listing identifier
     * @return saved relationship when present
     */
    Optional<SavedListing> findByDealerIdAndListingId(Long dealerId, Long listingId);

    /**
     * Loads a dealer's saved listings with nested listings fetched and newest saves first.
     *
     * @param dealerId dealer identifier
     * @param pageable pagination settings
     * @return saved-listing page
     */
    @Query("""
            SELECT sl FROM SavedListing sl JOIN FETCH sl.listing
            WHERE sl.dealer.id = :dealerId
            ORDER BY sl.createdAt DESC
            """)
    Page<SavedListing> findAllByDealerIdOrderByCreatedAtDesc(@Param("dealerId") Long dealerId, Pageable pageable);
}
