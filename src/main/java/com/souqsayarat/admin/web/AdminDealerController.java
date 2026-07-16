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
@RequestMapping("/api/admin/dealers")
public class AdminDealerController {

    private final ModerationService moderationService;

    /**
     * Creates the admin dealer controller with its moderation use case.
     *
     * @param moderationService moderation orchestration service
     */
    public AdminDealerController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    /**
     * Suspends a dealer account and its active sessions.
     *
     * @param dealerId positive dealer identifier
     * @return empty HTTP 204 response
     */
    @PostMapping("/{dealerId}/ban")
    public ResponseEntity<Void> banDealer(@PathVariable @Positive Long dealerId) {
        moderationService.banDealer(dealerId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Restores a previously suspended dealer account.
     *
     * @param dealerId positive dealer identifier
     * @return empty HTTP 204 response
     */
    @PostMapping("/{dealerId}/unban")
    public ResponseEntity<Void> unbanDealer(@PathVariable @Positive Long dealerId) {
        moderationService.unbanDealer(dealerId);
        return ResponseEntity.noContent().build();
    }
}
