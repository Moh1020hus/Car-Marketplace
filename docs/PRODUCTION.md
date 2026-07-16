# Backend production hardening

## Activate production validation

Set the Spring profile when deploying:

```text
SPRING_PROFILES_ACTIVE=prod
```

The application then refuses to start when database, JWT, or object-storage credentials still use local defaults, or when CORS still permits localhost. Local Docker development keeps the `dev` profile.

## Reverse proxy, TLS, and client IPs

Deploy the backend behind a TLS-terminating reverse proxy (nginx, Caddy, or the host's
load balancer). The application sets `server.forward-headers-strategy=framework`, so it
reads `X-Forwarded-For` / `X-Forwarded-Proto` and both the rate limiter and generated
URLs see the real client address and public scheme instead of the proxy's.

Two rules follow from that:

1. **The proxy must set (not merely pass through) the `X-Forwarded-*` headers** and the
   backend port must not be reachable directly from the internet — otherwise clients
   could spoof their IP to dodge the per-address rate limits.
2. **TLS and HSTS live at the proxy.** Terminate HTTPS there, redirect HTTP to HTTPS,
   and add `Strict-Transport-Security` at the proxy layer; the app itself serves plain
   HTTP on its internal port.

## Generated API documentation

`springdoc-openapi` serves the OpenAPI document at `/v3/api-docs` and Swagger UI at
`/swagger-ui.html`. Both are development aids: the **prod profile disables them
completely** (`application-prod.yml`), so nothing extra is exposed in production. Outside
prod they are anonymously readable.

## Dealer privacy

- `GET /api/dealers/{id}` returns only public marketplace fields: identifier, name, city, subscription tier, and creation timestamp.
- `GET /api/dealers/me` requires an application JWT and returns the authenticated dealer's private email and phone.
- Login, registration, and Google authentication continue returning the private dealer response to the account owner.

## API errors and request IDs

Every controller error uses this shape:

```json
{
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "fieldErrors": {
    "email": "must be a well-formed email address"
  },
  "timestamp": "2026-01-01T00:00:00Z",
  "path": "/api/dealers",
  "requestId": "..."
}
```

Clients may send a safe `X-Request-Id`; otherwise the backend generates one and returns it in the response header and error body.

## Rate limiting

The backend applies fixed-window budgets per authenticated dealer and per remote address for anonymous authentication:

| Category | Default per minute |
| --- | ---: |
| Authentication and registration | 20 |
| Image uploads | 30 |
| Conversation messages | 60 |
| Other API writes | 120 |

Exhausted budgets return HTTP `429` with `Retry-After`, `X-RateLimit-Limit`, and `X-RateLimit-Remaining`.

Password login also applies an account-keyed brake by lower-cased email. After five consecutive
credential failures it starts a 30-second exponential delay, doubling up to 15 minutes.
Throttled attempts deliberately return the ordinary `401 Invalid credentials` response rather
than revealing whether the account exists or is currently delayed. A successful login resets
the account counter.

Both built-in limiters are intentionally dependency-free and process-local. For a deployment
with multiple backend replicas, enforce shared limits at the API gateway or replace the counter
stores with Redis.

## Data integrity

Migration `V9__production_hardening.sql` adds:

- optimistic version columns for dealers and listings;
- row locks around subscription and listing-image quota checks;
- database checks for prices, years, mileage, statuses, message bodies, and search ranges;
- unique listing image ordering;
- normalized active-listing search indexes;
- persisted vehicle-make recommendation signals.

Image uploads also register compensating deletion so object storage does not retain a new object when its metadata transaction rolls back.

## Administrator bootstrap and moderation

Register and verify the administrator account first, set `ADMIN_BOOTSTRAP_EMAIL` to
its email, and restart the app. The startup promotion is idempotent. Sign in again
after promotion because tokens issued with the previous dealer role are rejected.

Administrator endpoints can remove listings and ban or unban dealers. A ban revokes
all refresh tokens and is enforced against already-issued access tokens on their next
request. See [moderation.md](moderation.md) for the endpoint and operating guide.

## Continuous integration

`.github/workflows/ci.yml` runs the full backend suite (`./mvnw test`) against a
Postgres 16 service container on every push and pull request. `.github/dependabot.yml`
opens weekly dependency-update PRs for Maven and the workflow actions themselves.

## Remaining production roadmap

The next product milestones still require provider and policy decisions: a production SMS provider for phone verification, payment/subscription webhooks, push notifications, and shared distributed rate limiting. Refresh-token rotation with reuse detection is in place; access tokens default to 15 minutes.
