package com.souqsayarat.messaging.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.messaging.application.ConversationResponse;
import com.souqsayarat.messaging.application.ConversationService;
import com.souqsayarat.messaging.application.MessageResponse;
import com.souqsayarat.shared.web.PageResponse;
import com.souqsayarat.shared.web.PaginationRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    /**
     * Creates the conversation HTTP adapter.
     *
     * @param conversationService messaging application service
     */
    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    /**
     * Lists conversations belonging to the authenticated dealer.
     *
     * @param principal authenticated dealer
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return conversation summary page
     */
    @GetMapping
    public PageResponse<ConversationResponse> list(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        return PageResponse.from(
                conversationService.listMine(principal.dealerId(), pagination.toPageRequest()));
    }

    /**
     * Returns conversation messages and marks incoming messages as read.
     *
     * @param id conversation identifier
     * @param principal authenticated dealer
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return chronological message page
     */
    @GetMapping("/{id}/messages")
    public PageResponse<MessageResponse> messages(
            @PathVariable Long id,
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        return PageResponse.from(
                conversationService.getMessages(id, principal.dealerId(), pagination.toPageRequest()));
    }

    /**
     * Sends a reply in a conversation owned by the authenticated participant.
     *
     * @param id conversation identifier
     * @param request validated message payload
     * @param principal authenticated dealer
     * @return HTTP 201 response containing the created message
     */
    @PostMapping("/{id}/messages")
    public ResponseEntity<MessageResponse> reply(
            @PathVariable Long id,
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        MessageResponse response = conversationService.reply(id, principal.dealerId(), request.message());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
