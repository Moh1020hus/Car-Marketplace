package com.souqsayarat.dealer.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.dealer.application.PasswordChangeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dealers/me/password")
public class DealerPasswordController {

    private final PasswordChangeService passwordChangeService;

    /**
     * Creates the HTTP adapter for the password-change use case.
     *
     * @param passwordChangeService password-change application service
     */
    public DealerPasswordController(PasswordChangeService passwordChangeService) {
        this.passwordChangeService = passwordChangeService;
    }

    /**
     * Changes or sets the password of the authenticated dealer.
     *
     * @param principal authenticated dealer principal
     * @param request validated current and replacement password payload
     * @return empty HTTP 204 response on success
     */
    @PutMapping
    public ResponseEntity<Void> change(
            @AuthenticationPrincipal DealerPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        passwordChangeService.changePassword(
                principal.dealerId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
