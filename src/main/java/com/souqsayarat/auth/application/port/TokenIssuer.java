package com.souqsayarat.auth.application.port;

public interface TokenIssuer {

    /**
     * Issues an application access token for the supplied dealer identity.
     *
     * @param dealerId dealer identifier stored as the token subject
     * @param email dealer email stored as a token claim
     * @return generated access token
     */
    String generateToken(Long dealerId, String email);
}
