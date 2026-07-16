package com.souqsayarat.dealer.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.dealer.application.AccountDeletionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dealers/me")
public class AccountDeletionController {

    private final AccountDeletionService accountDeletionService;

    /**
     * Creates the HTTP adapter for the account-deletion use case.
     *
     * @param accountDeletionService account-deletion application service
     */
    public AccountDeletionController(AccountDeletionService accountDeletionService) {
        this.accountDeletionService = accountDeletionService;
    }

    /**
     * Permanently deletes the authenticated account after fresh re-authentication.
     *
     * @param principal authenticated dealer principal
     * @param request validated re-authentication payload
     * @return empty HTTP 204 response after deletion
     */
    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal DealerPrincipal principal,
            @Valid @RequestBody DeleteAccountRequest request
    ) {
        accountDeletionService.deleteAccount(
                principal.dealerId(), request.password(), request.googleIdToken());
        return ResponseEntity.noContent().build();
    }
}
