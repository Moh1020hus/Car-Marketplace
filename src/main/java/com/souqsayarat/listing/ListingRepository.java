package com.souqsayarat.listing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ListingRepository extends JpaRepository<Listing, Long>, JpaSpecificationExecutor<Listing> {

    long countByDealerIdAndStatus(Long dealerId, ListingStatus status);

    @Modifying
    @Query("UPDATE Listing l SET l.boosted = false WHERE l.boosted = true AND l.boostedUntil < CURRENT_TIMESTAMP")
    int expireStaleBoosts();
}
