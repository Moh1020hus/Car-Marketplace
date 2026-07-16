package com.souqsayarat.admin.web;

import com.souqsayarat.admin.application.ModerationService;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/admin/listings")
public class AdminListingController {

    private final ModerationService moderationService;

    /**
     * Creates the admin listing controller with its moderation use case.
     *
     * @param moderationService moderation orchestration service
     */
    public AdminListingController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    /**
     * Removes a listing from public marketplace visibility.
     *
     * @param listingId positive listing identifier
     * @return empty HTTP 204 response
     */
    @PostMapping("/{listingId}/remove")
    public ResponseEntity<Void> removeListing(@PathVariable @Positive Long listingId) {
        moderationService.removeListing(listingId);
        return ResponseEntity.noContent().build();
    }
}
