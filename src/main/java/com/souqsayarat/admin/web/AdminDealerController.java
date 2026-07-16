package com.souqsayarat.admin.web;

import com.souqsayarat.admin.application.ModerationService;
import com.souqsayarat.dealer.application.SubscriptionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/admin/dealers")
public class AdminDealerController {

    private final ModerationService moderationService;
    private final SubscriptionService subscriptionService;

    /**
     * Creates the admin dealer controller with its moderation and subscription use cases.
     *
     * @param moderationService moderation orchestration service
     * @param subscriptionService subscription entitlement service
     */
    public AdminDealerController(ModerationService moderationService,
                                 SubscriptionService subscriptionService) {
        this.moderationService = moderationService;
        this.subscriptionService = subscriptionService;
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

    /**
     * Sets a dealer's subscription tier and expiry after a manually confirmed payment.
     *
     * @param dealerId positive dealer identifier
     * @param request validated tier and optional expiry
     * @return empty HTTP 204 response
     */
    @PutMapping("/{dealerId}/subscription")
    public ResponseEntity<Void> updateSubscription(
            @PathVariable @Positive Long dealerId,
            @Valid @RequestBody UpdateSubscriptionRequest request
    ) {
        subscriptionService.updateSubscription(dealerId, request.tier(), request.expiresAt());
        return ResponseEntity.noContent().build();
    }

    /**
     * Adds boost credits to a dealer after a manually confirmed credit sale.
     *
     * @param dealerId positive dealer identifier
     * @param request validated positive credit amount
     * @return empty HTTP 204 response
     */
    @PostMapping("/{dealerId}/boost-credits")
    public ResponseEntity<Void> grantBoostCredits(
            @PathVariable @Positive Long dealerId,
            @Valid @RequestBody GrantBoostCreditsRequest request
    ) {
        subscriptionService.grantBoostCredits(dealerId, request.credits());
        return ResponseEntity.noContent().build();
    }
}
