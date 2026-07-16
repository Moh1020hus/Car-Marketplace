package com.souqsayarat.dealer.web;

import jakarta.validation.constraints.Size;

public record DeleteAccountRequest(
        // Present for local accounts re-authenticating with their password.
        @Size(max = 72) String password,
        // Present for Google-only accounts re-authenticating with a fresh ID token.
        @Size(max = 4096) String googleIdToken
) {
}
