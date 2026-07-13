package com.souqsayarat.saved;

import com.souqsayarat.auth.DealerPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/saved-listings")
public class SavedListingController {

    private final SavedListingService savedListingService;

    public SavedListingController(SavedListingService savedListingService) {
        this.savedListingService = savedListingService;
    }

    @GetMapping
    public Page<SavedListingResponse> list(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return savedListingService.list(principal.dealerId(), PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping("/{listingId}")
    public ResponseEntity<Void> save(@PathVariable Long listingId, @AuthenticationPrincipal DealerPrincipal principal) {
        savedListingService.save(principal.dealerId(), listingId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{listingId}")
    public ResponseEntity<Void> unsave(@PathVariable Long listingId, @AuthenticationPrincipal DealerPrincipal principal) {
        savedListingService.unsave(principal.dealerId(), listingId);
        return ResponseEntity.noContent().build();
    }
}
