package com.souqsayarat.auth.infrastructure.google;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken.Payload;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.souqsayarat.auth.application.GoogleIdentity;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.security.GeneralSecurityException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GoogleTokenVerifierTests {

    /**
     * Verifies successful mapping from a verified Google token to the application identity model.
     *
     * @throws Exception when the mocked verifier contract raises an unexpected checked failure
     */
    @Test
    void returnsVerifiedGoogleIdentity() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        GoogleIdToken idToken = token("google-123", "user@example.com", true, "User");
        when(googleVerifier.verify("token")).thenReturn(idToken);

        GoogleIdentity identity = new GoogleTokenVerifier(googleVerifier).verify("token");

        assertThat(identity).isEqualTo(new GoogleIdentity("google-123", "user@example.com", "User"));
    }

    /**
     * Verifies that tokens without a positively verified email are rejected.
     *
     * @throws Exception when the mocked verifier contract raises an unexpected checked failure
     */
    @Test
    void rejectsMissingVerifiedEmail() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        GoogleIdToken idToken = token("google-123", "user@example.com", null, "User");
        when(googleVerifier.verify("token")).thenReturn(idToken);

        assertError(() -> new GoogleTokenVerifier(googleVerifier).verify("token"), ErrorType.UNAUTHORIZED);
    }

    /**
     * Verifies that Google public-key transport failures become service-unavailable errors.
     *
     * @throws Exception when mock setup fails
     */
    @Test
    void mapsPublicKeyFetchFailureToServiceUnavailable() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        when(googleVerifier.verify("token")).thenThrow(new IOException("network unavailable"));

        assertError(() -> new GoogleTokenVerifier(googleVerifier).verify("token"),
                ErrorType.SERVICE_UNAVAILABLE);
    }

    /**
     * Verifies that cryptographic verification failures become unauthorized errors.
     *
     * @throws Exception when mock setup fails
     */
    @Test
    void mapsCryptographicFailureToUnauthorized() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        when(googleVerifier.verify("token")).thenThrow(new GeneralSecurityException("bad signature"));

        assertError(() -> new GoogleTokenVerifier(googleVerifier).verify("token"), ErrorType.UNAUTHORIZED);
    }

    /**
     * Verifies that malformed Google token input becomes an unauthorized error.
     *
     * @throws Exception when mock setup fails
     */
    @Test
    void mapsMalformedTokenToUnauthorized() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        when(googleVerifier.verify("token")).thenThrow(new IllegalArgumentException("malformed token"));

        assertError(() -> new GoogleTokenVerifier(googleVerifier).verify("token"), ErrorType.UNAUTHORIZED);
    }

    /**
     * Creates a mocked Google token containing the supplied payload values.
     *
     * @param subject stable Google subject
     * @param email Google account email
     * @param emailVerified verification flag
     * @param name profile name
     * @return mocked Google token
     */
    private GoogleIdToken token(String subject, String email, Boolean emailVerified, String name) {
        GoogleIdToken idToken = mock(GoogleIdToken.class);
        Payload payload = new Payload()
                .setSubject(subject)
                .setEmail(email)
                .setEmailVerified(emailVerified);
        payload.set("name", name);
        when(idToken.getPayload()).thenReturn(payload);
        return idToken;
    }

    /**
     * Executes a verifier action and checks its application error category.
     *
     * @param action action expected to fail
     * @param type expected error category
     */
    private void assertError(ThrowingRunnable action, ErrorType type) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApplicationException.class)
                .satisfies(error -> assertThat(((ApplicationException) error).type()).isEqualTo(type));
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        /**
         * Executes an assertion action that may raise a checked verification failure.
         *
         * @throws Exception when execution fails
         */
        void run() throws Exception;
    }
}
