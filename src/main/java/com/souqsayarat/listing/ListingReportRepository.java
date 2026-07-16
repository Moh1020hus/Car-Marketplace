package com.souqsayarat.listing;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ListingReportRepository extends JpaRepository<ListingReport, Long> {

    /**
     * Checks whether a dealer has already reported a listing.
     *
     * @param reporterId reporting dealer identifier
     * @param listingId reported listing identifier
     * @return {@code true} when a report by that dealer for that listing exists
     */
    boolean existsByReporterIdAndListingId(Long reporterId, Long listingId);

    /**
     * Pages reports in one moderation status, newest first by page request ordering.
     *
     * @param status moderation status filter
     * @param pageable page request
     * @return matching report page
     */
    Page<ListingReport> findByStatus(ReportStatus status, Pageable pageable);
}
