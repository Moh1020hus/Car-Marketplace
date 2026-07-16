package com.souqsayarat.auth.web;

import com.souqsayarat.dealer.web.DealerResponse;

public record AuthenticationResponse(DealerResponse dealer, String token, String refreshToken) {
}
