package com.souqsayarat.listing.application;

import com.souqsayarat.listing.ListingReport;
import com.souqsayarat.listing.ReportReason;
import com.souqsayarat.listing.ReportStatus;

import java.time.Instant;

public record ListingReportResponse(
        Long id,
        Long listingId,
        Long reporterId,
        ReportReason reason,
        String comment,
        ReportStatus status,
        Instant createdAt
) {

    /**
     * Maps a persisted report entity onto the stable client-facing representation.
     *
     * @param report persisted listing report
     * @return report response
     */
    public static ListingReportResponse from(ListingReport report) {
        return new ListingReportResponse(
                report.getId(),
                report.getListing().getId(),
                report.getReporter().getId(),
                report.getReason(),
                report.getComment(),
                report.getStatus(),
                report.getCreatedAt());
    }
}
