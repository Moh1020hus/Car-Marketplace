package com.souqsayarat.admin.application;

import com.souqsayarat.dealer.application.DealerModerationService;
import com.souqsayarat.listing.ReportStatus;
import com.souqsayarat.listing.application.ListingCommandService;
import com.souqsayarat.listing.application.ListingReportService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ModerationServiceTests {

    /**
     * Verifies admin orchestration delegates to owning feature application services.
     */
    @Test
    void delegatesModerationActionsToOwningSlices() {
        ListingCommandService listingService = mock(ListingCommandService.class);
        DealerModerationService dealerService = mock(DealerModerationService.class);
        ListingReportService reportService = mock(ListingReportService.class);
        ModerationService service = new ModerationService(listingService, dealerService, reportService);

        service.removeListing(5L);
        service.banDealer(7L);
        service.unbanDealer(7L);
        service.reports(ReportStatus.OPEN, 0, 20);
        service.resolveReport(3L);
        service.dismissReport(4L);

        verify(listingService).removeByAdmin(5L);
        verify(dealerService).ban(7L);
        verify(dealerService).unban(7L);
        verify(reportService).reportsByStatus(ReportStatus.OPEN, 0, 20);
        verify(reportService).resolve(3L);
        verify(reportService).dismiss(4L);
    }
}
