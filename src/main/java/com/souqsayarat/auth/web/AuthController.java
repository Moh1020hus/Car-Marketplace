package com.souqsayarat.auth.web;

import com.souqsayarat.auth.application.AuthService;
import com.souqsayarat.auth.application.AuthService.AuthenticatedDealer;
import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.auth.application.RefreshTokenService.IssuedTokens;
import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.dealer.web.DealerResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;

    /**
     * Creates the HTTP adapter for authentication use cases.
     *
     * @param authService authentication application service
     * @param refreshTokenService session refresh and revocation service
     */
    public AuthController(AuthService authService, RefreshTokenService refreshTokenService) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * Authenticates local email/password credentials and returns a token pair.
     *
     * @param request validated login payload
     * @return access and refresh token response
     */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        IssuedTokens tokens = authService.login(request.email(), request.password());
        return new LoginResponse(tokens.accessToken(), tokens.refreshToken());
    }

    /**
     * Exchanges a valid refresh token for a fresh access and refresh token pair.
     *
     * @param request validated refresh-token payload
     * @return rotated token pair
     */
    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        IssuedTokens tokens = refreshTokenService.rotate(request.refreshToken());
        return new LoginResponse(tokens.accessToken(), tokens.refreshToken());
    }

    /**
     * Ends the session chain of the presented refresh token for the authenticated dealer.
     *
     * @param principal authenticated dealer principal
     * @param request validated refresh-token payload
     * @return empty HTTP 204 response, also for unknown tokens
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @AuthenticationPrincipal DealerPrincipal principal,
            @Valid @RequestBody RefreshTokenRequest request
    ) {
        refreshTokenService.revoke(request.refreshToken(), principal.dealerId());
        return ResponseEntity.noContent().build();
    }

    /**
     * Authenticates a Google ID token and returns the dealer with a token pair.
     *
     * @param request validated Google token payload
     * @return authenticated dealer with access and refresh tokens
     */
    @PostMapping("/google")
    public AuthenticationResponse google(@Valid @RequestBody GoogleAuthRequest request) {
        AuthenticatedDealer authenticated = authService.authenticateWithGoogle(request.idToken());
        return new AuthenticationResponse(DealerResponse.from(authenticated.dealer()),
                authenticated.tokens().accessToken(), authenticated.tokens().refreshToken());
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
