package com.souqsayarat.auth.application.port;

import com.souqsayarat.auth.application.GoogleIdentity;

public interface GoogleIdentityVerifier {

    /**
     * Verifies an external Google ID token and converts it to an application identity.
     *
     * @param idToken token issued by Google
     * @return verified Google identity
     */
    GoogleIdentity verify(String idToken);
}
