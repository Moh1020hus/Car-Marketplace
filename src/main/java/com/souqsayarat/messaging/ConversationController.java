package com.souqsayarat.messaging;

import com.souqsayarat.auth.DealerPrincipal;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    public Page<ConversationResponse> list(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return conversationService.listMine(principal.dealerId(), PageRequest.of(page, Math.min(size, 100)));
    }

    @GetMapping("/{id}/messages")
    public Page<MessageResponse> messages(
            @PathVariable Long id,
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return conversationService.getMessages(id, principal.dealerId(), PageRequest.of(page, Math.min(size, 100)));
    }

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
