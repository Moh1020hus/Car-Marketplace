package com.souqsayarat.admin.application;

import com.souqsayarat.dealer.application.DealerModerationService;
import com.souqsayarat.listing.ReportStatus;
import com.souqsayarat.listing.application.ListingCommandService;
import com.souqsayarat.listing.application.ListingReportResponse;
import com.souqsayarat.listing.application.ListingReportService;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class ModerationService {

    private final ListingCommandService listingCommandService;
    private final DealerModerationService dealerModerationService;
    private final ListingReportService listingReportService;

    /**
     * Creates the admin orchestration service from dealer and listing application services.
     *
     * @param listingCommandService listing state-change service
     * @param dealerModerationService dealer suspension service
     * @param listingReportService listing-report review service
     */
    public ModerationService(ListingCommandService listingCommandService,
                             DealerModerationService dealerModerationService,
                             ListingReportService listingReportService) {
        this.listingCommandService = listingCommandService;
        this.dealerModerationService = dealerModerationService;
        this.listingReportService = listingReportService;
    }

    /**
     * Removes a marketplace listing from public visibility.
     *
     * @param listingId listing to remove
     */
    public void removeListing(Long listingId) {
        listingCommandService.removeByAdmin(listingId);
    }

    /**
     * Suspends a dealer and terminates its refresh-token sessions.
     *
     * @param dealerId dealer to suspend
     */
    public void banDealer(Long dealerId) {
        dealerModerationService.ban(dealerId);
    }

    /**
     * Restores a previously suspended dealer.
     *
     * @param dealerId dealer to restore
     */
    public void unbanDealer(Long dealerId) {
        dealerModerationService.unban(dealerId);
    }

    /**
     * Pages listing reports in one moderation status for admin review.
     *
     * @param status moderation status filter
     * @param page zero-based page index
     * @param size validated page size
     * @return matching report page
     */
    public Page<ListingReportResponse> reports(ReportStatus status, int page, int size) {
        return listingReportService.reportsByStatus(status, page, size);
    }

    /**
     * Resolves an open listing report as valid and takes the reported listing down.
     *
     * @param reportId report to resolve
     */
    public void resolveReport(Long reportId) {
        listingReportService.resolve(reportId);
    }

    /**
     * Dismisses an open listing report as invalid without touching the listing.
     *
     * @param reportId report to dismiss
     */
    public void dismissReport(Long reportId) {
        listingReportService.dismiss(reportId);
    }
}
