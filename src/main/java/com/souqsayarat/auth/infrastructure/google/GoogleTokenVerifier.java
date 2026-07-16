package com.souqsayarat.auth.infrastructure.google;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken.Payload;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.souqsayarat.auth.application.GoogleIdentity;
import com.souqsayarat.auth.application.port.GoogleIdentityVerifier;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

@Service
public class GoogleTokenVerifier implements GoogleIdentityVerifier {

    private final GoogleIdTokenVerifier verifier;

    /**
     * Builds the Google verifier for the configured OAuth client audience.
     *
     * @param clientId Google OAuth web client identifier; blank disables Google authentication
     */
    @Autowired
    public GoogleTokenVerifier(@Value("${google.oauth.client-id:}") String clientId) {
        this.verifier = clientId == null || clientId.isBlank()
                ? null
                : new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                        .setAudience(List.of(clientId.trim()))
                        .build();
    }

    /**
     * Creates the adapter around a supplied Google verifier for isolated testing.
     *
     * @param verifier Google library verifier to delegate to
     */
    GoogleTokenVerifier(GoogleIdTokenVerifier verifier) {
        this.verifier = verifier;
    }

    /**
     * Verifies token signature, audience, subject, and verified email before mapping the identity.
     *
     * @param token encoded Google ID token
     * @return verified application identity
     * @throws ApplicationException when configuration, network, signature, or identity validation fails
     */
    @Override
    public GoogleIdentity verify(String token) {
        if (verifier == null) {
            throw new ApplicationException(ErrorType.SERVICE_UNAVAILABLE, "Google sign-in is not configured");
        }

        GoogleIdToken idToken;
        try {
            idToken = verifier.verify(token);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid Google token");
        } catch (IOException e) {
            throw new ApplicationException(ErrorType.SERVICE_UNAVAILABLE,
                    "Google sign-in verification is temporarily unavailable");
        }

        if (idToken == null) {
            throw new ApplicationException(ErrorType.UNAUTHORIZED, "Invalid Google token");
        }

        Payload payload = idToken.getPayload();
        String subject = payload.getSubject();
        String email = payload.getEmail();
        if (subject == null || subject.isBlank() || email == null || email.isBlank()
                || !Boolean.TRUE.equals(payload.getEmailVerified())) {
            throw new ApplicationException(ErrorType.UNAUTHORIZED,
                    "Google account has no verified identity and email");
        }

        return new GoogleIdentity(subject, email, (String) payload.get("name"));
    }
}
