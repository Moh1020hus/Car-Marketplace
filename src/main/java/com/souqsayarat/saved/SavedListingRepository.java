package com.souqsayarat.saved;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SavedListingRepository extends JpaRepository<SavedListing, Long> {

    Optional<SavedListing> findByDealerIdAndListingId(Long dealerId, Long listingId);

    @Query("""
            SELECT sl FROM SavedListing sl JOIN FETCH sl.listing
            WHERE sl.dealer.id = :dealerId
            ORDER BY sl.createdAt DESC
            """)
    Page<SavedListing> findAllByDealerIdOrderByCreatedAtDesc(@Param("dealerId") Long dealerId, Pageable pageable);
}
