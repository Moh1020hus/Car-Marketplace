package com.souqsayarat.config;

import com.souqsayarat.shared.web.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ApiRateLimitFilterTests {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-01-01T00:00:10Z"), ZoneOffset.UTC);

    /**
     * Verifies that repeated anonymous authentication requests are rejected after their configured budget.
     *
     * @throws Exception when servlet filter execution fails
     */
    @Test
    void rejectsAuthenticationRequestsAboveConfiguredBudget() throws Exception {
        ApiRateLimitFilter filter = filterWithAuthenticationLimit(2);

        assertThat(invoke(filter, "POST", "/api/auth/login", "192.0.2.10").getStatus()).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/login", "192.0.2.10").getStatus()).isEqualTo(200);

        MockHttpServletResponse rejected = invoke(filter, "POST", "/api/auth/login", "192.0.2.10");
        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(rejected.getHeader("Retry-After")).isEqualTo("50");
        assertThat(rejected.getContentAsString()).contains("\"code\":\"RATE_LIMITED\"");
    }

    /**
     * Verifies that password-reset endpoints share the strict authentication budget.
     *
     * @throws Exception when servlet filter execution fails
     */
    @Test
    void metersPasswordResetEndpointsUnderAuthenticationBudget() throws Exception {
        ApiRateLimitFilter filter = filterWithAuthenticationLimit(1);

        assertThat(invoke(filter, "POST", "/api/auth/password/forgot", "192.0.2.20").getStatus()).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/password/reset", "192.0.2.20").getStatus()).isEqualTo(429);
    }

    /**
     * Verifies that token refresh shares the strict authentication budget.
     *
     * @throws Exception when servlet filter execution fails
     */
    @Test
    void metersRefreshEndpointUnderAuthenticationBudget() throws Exception {
        ApiRateLimitFilter filter = filterWithAuthenticationLimit(1);

        assertThat(invoke(filter, "POST", "/api/auth/refresh", "192.0.2.30").getStatus()).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/refresh", "192.0.2.30").getStatus()).isEqualTo(429);
    }

    /**
     * Verifies email-verification requests share the strict authentication budget.
     *
     * @throws Exception when servlet filter execution fails
     */
    @Test
    void metersEmailVerificationEndpointsUnderAuthenticationBudget() throws Exception {
        ApiRateLimitFilter filter = filterWithAuthenticationLimit(1);

        assertThat(invoke(filter, "POST", "/api/auth/email-verification/request", "192.0.2.30").getStatus())
                .isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/email-verification/confirm", "192.0.2.30").getStatus())
                .isEqualTo(429);
    }

    /**
     * Verifies that counters are isolated by remote address and read requests remain unmetered.
     *
     * @throws Exception when servlet filter execution fails
     */
    @Test
    void isolatesAnonymousClientsAndSkipsReadRequests() throws Exception {
        ApiRateLimitFilter filter = filterWithAuthenticationLimit(1);

        assertThat(invoke(filter, "POST", "/api/auth/google", "192.0.2.10").getStatus()).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/google", "192.0.2.11").getStatus()).isEqualTo(200);
        assertThat(invoke(filter, "GET", "/api/listings", "192.0.2.10").getStatus()).isEqualTo(200);
    }

    /**
     * Creates a filter with a small authentication budget and generous other write budgets.
     *
     * @param authenticationLimit authentication requests allowed per window
     * @return configured rate-limit filter
     */
    private ApiRateLimitFilter filterWithAuthenticationLimit(int authenticationLimit) {
        RateLimitProperties properties = new RateLimitProperties(
                true, Duration.ofMinutes(1), authenticationLimit, 30, 60, 120);
        return new ApiRateLimitFilter(properties, FIXED_CLOCK);
    }

    /**
     * Executes one synthetic HTTP request through the supplied filter.
     *
     * @param filter filter under test
     * @param method HTTP method
     * @param path request path
     * @param remoteAddress remote client address
     * @return captured HTTP response
     * @throws Exception when filter execution fails
     */
    private MockHttpServletResponse invoke(
            ApiRateLimitFilter filter, String method, String path, String remoteAddress) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(remoteAddress);
        request.setAttribute(RequestIdFilter.REQUEST_ATTRIBUTE, "rate-limit-test");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
