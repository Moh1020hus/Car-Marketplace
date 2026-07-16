package com.souqsayarat.messaging.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.messaging.application.ConversationResponse;
import com.souqsayarat.messaging.application.ConversationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/listings/{listingId}/conversations")
public class ListingConversationController {

    private final ConversationService conversationService;

    /**
     * Creates the listing-scoped conversation HTTP adapter.
     *
     * @param conversationService messaging application service
     */
    public ListingConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    /**
     * Starts or continues a buyer conversation about a listing.
     *
     * @param listingId listing being discussed
     * @param request validated initial message
     * @param principal authenticated buyer
     * @return HTTP 201 response containing the conversation summary
     */
    @PostMapping
    public ResponseEntity<ConversationResponse> start(
            @PathVariable Long listingId,
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        ConversationResponse response = conversationService.startOrContinue(listingId, principal.dealerId(), request.message());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
