package com.souqsayarat.auth.security;

import com.souqsayarat.dealer.DealerRole;

public record DealerPrincipal(Long dealerId, DealerRole role) {
}
