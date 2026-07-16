package com.souqsayarat.saved.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.saved.application.SavedListingResponse;
import com.souqsayarat.saved.application.SavedListingService;
import com.souqsayarat.shared.web.PageResponse;
import com.souqsayarat.shared.web.PaginationRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/saved-listings")
public class SavedListingController {

    private final SavedListingService savedListingService;

    /**
     * Creates the saved-listing HTTP adapter.
     *
     * @param savedListingService saved-listing application service
     */
    public SavedListingController(SavedListingService savedListingService) {
        this.savedListingService = savedListingService;
    }

    /**
     * Lists saved listings for the authenticated dealer.
     *
     * @param principal authenticated dealer
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return saved listing page
     */
    @GetMapping
    public PageResponse<SavedListingResponse> list(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        return PageResponse.from(
                savedListingService.list(principal.dealerId(), pagination.toPageRequest()));
    }

    /**
     * Saves a listing for the authenticated dealer.
     *
     * @param listingId listing identifier
     * @param principal authenticated dealer
     * @return empty HTTP 204 response
     */
    @PostMapping("/{listingId}")
    public ResponseEntity<Void> save(@PathVariable Long listingId, @AuthenticationPrincipal DealerPrincipal principal) {
        savedListingService.save(principal.dealerId(), listingId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Removes a listing from the authenticated dealer's saved collection.
     *
     * @param listingId listing identifier
     * @param principal authenticated dealer
     * @return empty HTTP 204 response
     */
    @DeleteMapping("/{listingId}")
    public ResponseEntity<Void> unsave(@PathVariable Long listingId, @AuthenticationPrincipal DealerPrincipal principal) {
        savedListingService.unsave(principal.dealerId(), listingId);
        return ResponseEntity.noContent().build();
    }
}
