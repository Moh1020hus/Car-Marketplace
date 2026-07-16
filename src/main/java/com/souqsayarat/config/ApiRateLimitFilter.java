package com.souqsayarat.config;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.shared.web.RequestIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final Pattern IMAGE_UPLOAD_PATH =
            Pattern.compile("/api/listings/\\d+/images");
    private static final Pattern START_CONVERSATION_PATH =
            Pattern.compile("/api/listings/\\d+/conversations");
    private static final Pattern REPLY_PATH =
            Pattern.compile("/api/conversations/\\d+/messages");
    private static final Pattern REPORT_PATH =
            Pattern.compile("/api/listings/\\d+/reports");
    private static final long CLEANUP_INTERVAL = 1_000;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final Map<RateLimitKey, WindowCounter> counters = new ConcurrentHashMap<>();
    private final AtomicLong attempts = new AtomicLong();

    /**
     * Creates the API rate-limit filter with configured budgets and a deterministic clock.
     *
     * @param properties rate-limit configuration
     * @param clock clock used to calculate fixed windows
     */
    public ApiRateLimitFilter(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Enforces category-specific request budgets before delegating to API controllers.
     *
     * @param request current HTTP request
     * @param response current HTTP response
     * @param filterChain remaining servlet filter chain
     * @throws ServletException when downstream request handling fails
     * @throws IOException when response processing fails
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        RateLimitRule rule = ruleFor(request);
        if (!properties.enabled() || rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        RateLimitDecision decision = acquire(rule, clientKey(request));
        response.setHeader("X-RateLimit-Limit", Integer.toString(rule.limit()));
        response.setHeader("X-RateLimit-Remaining", Integer.toString(decision.remaining()));
        if (!decision.allowed()) {
            response.setHeader("Retry-After", Long.toString(decision.retryAfterSeconds()));
            writeRateLimitError(request, response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Classifies write requests into authentication, upload, messaging (including listing
     * reports), or general mutation budgets.
     *
     * @param request current HTTP request
     * @return matching rate-limit rule, or {@code null} for unmetered requests
     */
    private RateLimitRule ruleFor(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if (!path.startsWith("/api/") || !isWriteMethod(method)) {
            return null;
        }

        if ("POST".equals(method) && (
                "/api/auth/login".equals(path)
                        || "/api/auth/google".equals(path)
                        || "/api/auth/refresh".equals(path)
                        || "/api/auth/password/forgot".equals(path)
                        || "/api/auth/password/reset".equals(path)
                        || "/api/auth/email-verification/request".equals(path)
                        || "/api/auth/email-verification/confirm".equals(path)
                        || "/api/dealers".equals(path))) {
            return new RateLimitRule("authentication", properties.authenticationRequests());
        }
        if ("POST".equals(method) && IMAGE_UPLOAD_PATH.matcher(path).matches()) {
            return new RateLimitRule("upload", properties.uploadRequests());
        }
        if ("POST".equals(method) && (
                START_CONVERSATION_PATH.matcher(path).matches()
                        || REPLY_PATH.matcher(path).matches()
                        || REPORT_PATH.matcher(path).matches())) {
            return new RateLimitRule("message", properties.messageRequests());
        }
        return new RateLimitRule("write", properties.writeRequests());
    }

    /**
     * Reports whether an HTTP method can mutate server state.
     *
     * @param method HTTP method
     * @return {@code true} for POST, PUT, PATCH, or DELETE
     */
    private boolean isWriteMethod(String method) {
        return "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
    }

    /**
     * Uses the authenticated dealer when available and otherwise isolates counters by remote address.
     *
     * @param request current HTTP request
     * @return stable rate-limit client key
     */
    private String clientKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof DealerPrincipal principal) {
            return "dealer:" + principal.dealerId();
        }
        return "ip:" + request.getRemoteAddr();
    }

    /**
     * Atomically consumes one request from the current fixed window.
     *
     * @param rule selected request rule
     * @param clientKey authenticated dealer or remote-address key
     * @return rate-limit decision and response metadata
     */
    private RateLimitDecision acquire(RateLimitRule rule, String clientKey) {
        long now = clock.instant().getEpochSecond();
        long windowSeconds = Math.max(1, properties.window().toSeconds());
        long windowStart = Math.floorDiv(now, windowSeconds) * windowSeconds;
        RateLimitKey key = new RateLimitKey(rule.name(), clientKey);
        AtomicReference<WindowCounter> observed = new AtomicReference<>();

        counters.compute(key, (ignored, current) -> {
            WindowCounter next = current == null || current.windowStart() != windowStart
                    ? new WindowCounter(windowStart, 1)
                    : new WindowCounter(windowStart, current.requests() + 1);
            observed.set(next);
            return next;
        });

        cleanupExpiredWindows(windowStart);
        WindowCounter counter = observed.get();
        int remaining = Math.max(0, rule.limit() - counter.requests());
        long retryAfter = Math.max(1, windowStart + windowSeconds - now);
        return new RateLimitDecision(counter.requests() <= rule.limit(), remaining, retryAfter);
    }

    /**
     * Periodically removes expired client windows to keep the in-memory limiter bounded.
     *
     * @param activeWindowStart start timestamp of the current fixed window
     */
    private void cleanupExpiredWindows(long activeWindowStart) {
        if (attempts.incrementAndGet() % CLEANUP_INTERVAL != 0) {
            return;
        }
        counters.entrySet().removeIf(entry -> entry.getValue().windowStart() < activeWindowStart);
    }

    /**
     * Writes a standardized JSON error when a request budget is exhausted.
     *
     * @param request rejected HTTP request
     * @param response current HTTP response
     * @throws IOException when the response body cannot be written
     */
    private void writeRateLimitError(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        String body = ("{\"code\":\"RATE_LIMITED\","
                + "\"message\":\"Too many requests; try again later\","
                + "\"fieldErrors\":{},\"timestamp\":\"%s\","
                + "\"path\":\"%s\",\"requestId\":\"%s\"}").formatted(
                Instant.now(clock),
                escapeJson(request.getRequestURI()),
                escapeJson(requestId(request))
        );
        response.getWriter().write(body);
    }

    /**
     * Reads the request correlation identifier assigned by the request-ID filter.
     *
     * @param request current HTTP request
     * @return existing request identifier or a generated fallback
     */
    private String requestId(HttpServletRequest request) {
        Object value = request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE);
        return value instanceof String requestId ? requestId : UUID.randomUUID().toString();
    }

    /**
     * Escapes dynamic values before embedding them in the small filter-level JSON response.
     *
     * @param value untrusted response value
     * @return JSON-safe string content
     */
    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private record RateLimitRule(String name, int limit) {
    }

    private record RateLimitKey(String rule, String client) {
    }

    private record WindowCounter(long windowStart, int requests) {
    }

    private record RateLimitDecision(boolean allowed, int remaining, long retryAfterSeconds) {
    }
}
