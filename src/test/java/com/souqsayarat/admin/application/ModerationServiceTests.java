package com.souqsayarat.admin.application;

import com.souqsayarat.dealer.application.DealerModerationService;
import com.souqsayarat.listing.application.ListingCommandService;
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
        ModerationService service = new ModerationService(listingService, dealerService);

        service.removeListing(5L);
        service.banDealer(7L);
        service.unbanDealer(7L);

        verify(listingService).removeByAdmin(5L);
        verify(dealerService).ban(7L);
        verify(dealerService).unban(7L);
    }
}
