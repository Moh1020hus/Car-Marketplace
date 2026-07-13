package com.souqsayarat.messaging;

import com.souqsayarat.auth.DealerPrincipal;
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

    public ListingConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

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
