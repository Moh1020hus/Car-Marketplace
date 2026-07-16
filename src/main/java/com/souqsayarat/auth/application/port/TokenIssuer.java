package com.souqsayarat.auth.application.port;

import com.souqsayarat.dealer.DealerRole;

public interface TokenIssuer {

    /**
     * Issues an application access token for the supplied dealer identity and role.
     *
     * @param dealerId dealer identifier stored as the token subject
     * @param email dealer email stored as a token claim
     * @param role authorization role stored as a token claim
     * @return generated access token
     */
    String generateToken(Long dealerId, String email, DealerRole role);
}
