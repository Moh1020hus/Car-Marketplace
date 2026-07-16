package com.souqsayarat.auth.web;

import com.souqsayarat.auth.application.AuthService;
import com.souqsayarat.auth.application.AuthService.AuthenticatedDealer;
import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.dealer.web.DealerResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    /**
     * Creates the HTTP adapter for authentication use cases.
     *
     * @param authService authentication application service
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Authenticates local email/password credentials and returns an application token.
     *
     * @param request validated login payload
     * @return token response
     */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return new LoginResponse(authService.login(request.email(), request.password()));
    }

    /**
     * Authenticates a Google ID token and returns the dealer with an application token.
     *
     * @param request validated Google token payload
     * @return authenticated dealer and application token
     */
    @PostMapping("/google")
    public AuthenticationResponse google(@Valid @RequestBody GoogleAuthRequest request) {
        AuthenticatedDealer authenticated = authService.authenticateWithGoogle(request.idToken());
        return new AuthenticationResponse(DealerResponse.from(authenticated.dealer()), authenticated.token());
    }

    /**
     * Links a Google identity to the currently authenticated dealer.
     *
     * @param principal authenticated dealer principal
     * @param request validated Google token payload
     * @return updated dealer response
     */
    @PostMapping("/google/link")
    public DealerResponse linkGoogle(
            @AuthenticationPrincipal DealerPrincipal principal,
            @Valid @RequestBody GoogleAuthRequest request
    ) {
        return DealerResponse.from(authService.linkGoogle(principal.dealerId(), request.idToken()));
    }
}
