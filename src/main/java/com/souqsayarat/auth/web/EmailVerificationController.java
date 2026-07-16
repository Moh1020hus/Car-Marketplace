package com.souqsayarat.auth.web;

import com.souqsayarat.dealer.application.ContactVerificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/email-verification")
public class EmailVerificationController {

    private final ContactVerificationService contactVerificationService;

    /**
     * Creates the HTTP adapter for local-account email verification.
     *
     * @param contactVerificationService email-verification application service
     */
    public EmailVerificationController(ContactVerificationService contactVerificationService) {
        this.contactVerificationService = contactVerificationService;
    }

    /**
     * Requests a fresh email code while keeping account existence private.
     *
     * @param request validated email payload
     * @return empty HTTP 204 response for every valid request
     */
    @PostMapping("/request")
    public ResponseEntity<Void> request(@Valid @RequestBody EmailVerificationRequest request) {
        contactVerificationService.requestEmailVerification(request.email());
        return ResponseEntity.noContent().build();
    }

    /**
     * Confirms ownership of a local account email and returns its first access token.
     *
     * @param request validated email and code payload
     * @return application access token
     */
    @PostMapping("/confirm")
    public LoginResponse confirm(@Valid @RequestBody EmailVerificationConfirmRequest request) {
        String token = contactVerificationService.confirmEmailVerification(
                request.email(), request.code());
        return new LoginResponse(token);
    }
}
