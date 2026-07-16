package com.souqsayarat.admin.application;

import com.souqsayarat.dealer.application.DealerModerationService;
import com.souqsayarat.listing.application.ListingCommandService;
import org.springframework.stereotype.Service;

@Service
public class ModerationService {

    private final ListingCommandService listingCommandService;
    private final DealerModerationService dealerModerationService;

    /**
     * Creates the admin orchestration service from dealer and listing application services.
     *
     * @param listingCommandService listing state-change service
     * @param dealerModerationService dealer suspension service
     */
    public ModerationService(ListingCommandService listingCommandService,
                             DealerModerationService dealerModerationService) {
        this.listingCommandService = listingCommandService;
        this.dealerModerationService = dealerModerationService;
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
}
