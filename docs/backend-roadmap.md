# Backend feature roadmap

This roadmap turns the gap analysis (2026-07-16 security audit) into an ordered implementation
plan. Features are built **one at a time**, each on its own branch, each keeping the hexagonal
vertical-slice architecture described in `docs/backend-architecture.md` and each verified by the
layered test strategy in `docs/backend-testing.md`.

## Conventions that apply to every feature

Every feature below follows the same recipe, so it is stated once here instead of repeated:

1. **Package layout** — new code lands in the owning feature slice:
   `feature root` (entities + repositories), `feature.application` (use cases, commands,
   read models), `feature.application.port` (outbound interfaces), `feature.infrastructure`
   (adapters), `feature.web` (controllers + validated request records).
2. **SOLID guardrails** — services stay single-purpose (split command/query when a service
   grows both), external effects go behind an application-owned port (DIP), ports expose only
   what their one consumer needs (ISP), and new behavior is added by new adapters or new
   services rather than by widening existing ones (OCP). `ArchitectureTests` must stay green;
   it mechanically enforces most of this.
3. **Errors** — services throw `ApplicationException` with an existing `ErrorType`;
   new HTTP mappings require extending `ErrorType` + `ApiExceptionHandler` in the same change.
4. **Database** — one Flyway migration per feature, next free version number, additive only;
   entity column lengths mirror the migration.
5. **Validation** — every request record carries `@NotBlank`/`@Size`/range constraints that
   match the schema; no unbounded strings.
6. **Rate limiting** — new write endpoints inherit the generic `write` budget automatically;
   anything authentication-shaped (login, OTP request, reset) must be added to the
   `authentication` rule in `ApiRateLimitFilter.ruleFor`.
7. **Security config** — new public endpoints are explicitly listed in `SecurityConfig`;
   everything else stays `authenticated()` by default.
8. **Documentation** — Javadoc on every constructor and method (enforced by
   `DocumentationTests`), a section added or updated in the relevant `docs/*.md`, and the
   Postman collection extended with the new requests.
9. **Tests** — unit tests for each new service (ports mocked), adapter tests for each new
   adapter, web integration tests for each new endpoint (happy path + authorization +
   validation failure), and a `ApiSecurityIntegrationTests` case for each new auth rule.
10. **Definition of done** — full suite green (`.\mvnw.cmd test`), docs updated, verified
    end-to-end against the Flutter app or Postman.

---

## Phase 1 — Account lifecycle and security

### 1. Verification-code channel (foundation) — ✅ shipped 2026-07-16

Every later account flow (reset, verification) needs a way to deliver a one-time code.
Built first, alone, so the flows that depend on it stay small.

- **Ports** (consumer-owned, per ISP): `auth.application.port.VerificationCodeSender`
  with `send(destination, code, purpose)`; `auth.application.port.CodeGenerator` so tests
  and flows control randomness and length.
- **Adapters** in `auth.infrastructure.notification`:
  - `LoggingCodeSender` — dev default, writes the code to the application log.
  - `SmtpCodeSender` — `spring-boot-starter-mail`, activated when `mail.*` properties are set.
  - The port signature is channel-neutral so an SMS/WhatsApp adapter can be added later
    without touching any use case (email delivery from Syria is unreliable; expect to add an
    SMS gateway adapter once one is chosen).
- **Config**: `notification.channel` property selects the adapter (`@ConditionalOnProperty`);
  `ProductionConfigurationValidator` fails prod startup when the logging sender is active.
- **Tests**: adapter unit tests; a fake sender fixture in `support` for later features.
- **Docs**: new `docs/notifications.md` (channel selection, adding an adapter).
- **Size**: S.

### 2. Password reset — ✅ shipped 2026-07-16

- **Entity** `auth/PasswordResetCode` + repository: dealer FK, BCrypt-hashed code, purpose,
  expiry (15 min), attempt counter, consumed flag. Migration `V10__password_reset_codes.sql`.
- **Service** `auth.application.PasswordResetService` (single responsibility: reset only):
  - `requestReset(email)` — always succeeds from the caller's view (no account enumeration);
    when the account exists and is a local account, generates a code via `CodeGenerator`,
    stores its hash, sends via `VerificationCodeSender`. Invalidate prior codes.
  - `confirmReset(email, code, newPassword)` — verifies hash, expiry, and attempt budget
    (max 5 tries per code), rotates the password through the existing `PasswordHasher`,
    consumes the code, and revokes refresh tokens once feature 4 exists.
- **Web**: `POST /api/auth/password/forgot`, `POST /api/auth/password/reset` — both
  `permitAll` in `SecurityConfig` and both added to the `authentication` rate-limit rule.
- **Tests**: service unit tests (expiry, reuse, attempt exhaustion, enumeration-safe
  response), web integration tests, security test for the rate limit.
- **Docs**: `docs/account-lifecycle.md` started (flows + sequence of states).
- **Size**: M.

### 3. Change password and set password (Google accounts) — ✅ shipped 2026-07-16

- **Service**: extend `DealerService`? No — new `dealer.application.PasswordChangeService`
  (SRP; `DealerService` stays registration/profile only). Rules:
  - Local account: requires the current password (verified via `PasswordHasher.matches`).
  - Google account with `passwordHash == null`: may set a first password without a current
    one — this is the fallback login when Google is unreachable from Syria.
- **Web**: `PUT /api/dealers/me/password` with `@Size(min = 8, max = 72)` on the new password.
- **Tests**: unit (both account kinds, wrong current password), web integration.
- **Size**: S.

### 4. Refresh tokens, logout, and revocation — ✅ shipped 2026-07-16

Access tokens currently live 24 h and cannot be revoked. Target: 15-minute access tokens plus
rotating, revocable refresh tokens.

- **Entity** `auth/RefreshToken` + repository: dealer FK, SHA-256 token hash, family id,
  expiry (30 days), `revoked_at`, `replaced_by`. Migration `V11__refresh_tokens.sql`.
- **Service** `auth.application.RefreshTokenService`:
  - `issue(dealer)` — random 256-bit token, store hash, return raw once.
  - `rotate(rawToken)` — validate, revoke old, issue successor; **reuse detection**: a token
    that was already rotated revokes its whole family (stolen-token mitigation).
  - `revokeAll(dealerId)` — used by logout-everywhere, password reset/change, account deletion.
- **Port note**: `TokenIssuer` stays as-is for access tokens (ISP — refresh persistence is a
  different concern and lives in the service + repository).
- **Web**: `POST /api/auth/refresh` (permitAll, authentication rate-limit rule),
  `POST /api/auth/logout` (authenticated; revokes the presented refresh token).
  Login/register/Google responses now return `{accessToken, refreshToken}` — coordinate the
  Flutter client change in the same working session; drop `jwt.expiration-minutes`
  default to 15 only after the app ships refresh support.
- **Tests**: unit (rotation, reuse-detection, expiry), web integration, security tests.
- **Docs**: `docs/account-lifecycle.md` token section, `docs/PRODUCTION.md` secret notes.
- **Size**: L. Highest-risk change in phase 1; do not batch with anything else.

### 5. Account deletion (Play Store requirement) — ✅ shipped 2026-07-16

- **Service** `dealer.application.AccountDeletionService` orchestrating, via existing
  application services (never other features' repositories): listing removal with storage
  cleanup (`ListingImageService` after-commit deletion already exists), refresh-token
  revocation, then dealer row deletion.
- **Messaging decision**: conversations where the dealer participates are deleted with the
  account (simplest honest behavior for a marketplace; revisit if counterpart history must
  survive). Migration `V12__account_delete_cascade.sql` adds the missing `ON DELETE CASCADE`
  paths (conversations, messages, saved listings, search history, reset codes, refresh tokens).
- **Web**: `DELETE /api/dealers/me` requiring re-authentication in the body: local accounts
  present their password; Google-only accounts present a fresh Google ID token.
- **Tests**: unit, repository integration (cascades), web integration (re-auth failure),
  storage cleanup assertion.
- **Docs**: `docs/account-lifecycle.md`; note the Play Console data-deletion URL requirement.
- **Size**: M.

### 6. Per-account login throttling ? ? shipped 2026-07-16

IP rate limiting under-protects users behind Syrian carrier NAT (shared IPs). Add an
account-keyed brake alongside it.

- **Service** `auth.application.LoginAttemptService` — in-memory, `Clock`-injected (same
  pattern as `ApiRateLimitFilter`): exponential backoff per lower-cased email after 5
  consecutive failures, reset on success. `AuthService.login` consults it first and throws
  the existing uniform `UNAUTHORIZED` error (no lockout oracle).
- **Tests**: unit tests with a mutable clock; integration test proving the uniform message.
- **Size**: S.

### 7. Contact verification (email shipped; phone pending)

- **Shipped (email)**: migration `V11__dealer_email_verification.sql` adds
  `email_verified`; existing accounts are grandfathered as verified and new local accounts
  start unverified. `dealer.application.ContactVerificationService` reuses `CodeGenerator`,
  `VerificationCodeSender`, the hashed-code table, expiry, and attempt limits.
- **Public flow**: registration sends a code without issuing a token; resend and confirmation
  are exposed at `/api/auth/email-verification/request` and `/confirm`. Login returns the
  stable `EMAIL_NOT_VERIFIED` error until confirmation. The Flutter flow is shipped.
- **Google**: accounts are verified from Google's signed `email_verified=true` claim.
- **Pending (phone)**: add `phone_verified`, SMS delivery, `/api/dealers/me/verification`
  endpoints, and the optional `features.require-verified-phone` listing-creation gate.
- **Remaining size**: M.

---

## Phase 2 — Trust and moderation

### 8. Roles and admin moderation (shipped 2026-07-16)

- **Migration** `V14__dealer_roles_and_moderation.sql`: `role VARCHAR(20) NOT NULL DEFAULT 'DEALER'`,
  plus `banned_at TIMESTAMPTZ NULL` on dealers. New `ListingStatus.REMOVED` value.
- **Token/identity**: `TokenIssuer.generateToken` gains a role claim; `JwtService` +
  `JwtAuthenticationFilter` map it to `ROLE_DEALER` / `ROLE_ADMIN`. `DealerPrincipal` carries
  the role. Banned dealers fail authentication at the filter (token still parses, principal
  rejected) and login.
- **Web**: new `admin` slice — `admin.web.AdminListingController`
  (`POST /api/admin/listings/{id}/remove`), `admin.web.AdminDealerController`
  (`POST /api/admin/dealers/{id}/ban`, `/unban`, `PUT /api/admin/dealers/{id}/subscription`
  arrives with feature 11). `SecurityConfig`: `/api/admin/**` → `hasRole("ADMIN")`.
- **Application**: `admin.application.ModerationService` delegating to listing/dealer
  application services (cross-slice calls stay in the application layer; ArchUnit keeps
  repositories private to their slice).
- **Bootstrap**: `ADMIN_BOOTSTRAP_EMAIL` env var; an idempotent startup runner promotes that
  existing account (mirrors the `StorageConfig` runner pattern).
- **Tests**: security tests (dealer forbidden from admin routes, banned dealer rejected),
  moderation unit tests, web integration.
- **Docs**: new `docs/moderation.md`.
- **Size**: L.

### 9. Listing reports — ✅ shipped 2026-07-16

- **Entity** `listing/ListingReport` + repository: reporter FK, listing FK, reason enum
  (SCAM, WRONG_INFO, SOLD_ELSEWHERE, OTHER), bounded comment `@Size(max = 500)`, status
  (OPEN, RESOLVED, DISMISSED). Migration `V15__listing_reports.sql` with a unique
  `(reporter, listing)` constraint (one report per user per listing) and cascade
  deletes from both listing and reporter.
- **Web**: `POST /api/listings/{id}/reports` (authenticated, message rate-limit rule);
  admin: `GET /api/admin/reports?status=OPEN`, `POST /api/admin/reports/{id}/resolve|dismiss`
  — resolve marks the report valid and invokes feature 8's takedown; dismiss closes it
  without touching the listing. Review flows through `ModerationService` into
  `listing.application.ListingReportService` (repositories stay slice-private).
- **Tests**: unit, web integration, duplicate-report conflict test.
- **Size**: M.

---

## Phase 3 — Monetization enforcement

### 10. Subscription management — ✅ shipped 2026-07-16

Payments in Syria are realistically manual (cash/hawala), so the design makes entitlement
first-class and the payment rail pluggable later.

- **Migration** `V16__subscription_expiry.sql`: nullable `subscription_expires_at` on dealers
  (NULL = no expiry: normal for FREE, admin-granted indefinite for paid tiers).
- **Application**: `dealer.application.SubscriptionService` — the *only* place that answers
  entitlement questions (`effectiveTier(dealer)` returns FREE when expired). `ListingCommandService`
  switched from reading the enum directly to this service (SRP: quota policy leaves the CRUD
  service). `PUT /api/admin/dealers/{id}/subscription` sets tier + expiry after a manual payment
  (FREE never carries an expiry; paid expiry must be in the future).
- **Scheduler**: `dealer.infrastructure.scheduling.SubscriptionExpiryScheduler` bulk-downgrades
  expired rows (same pattern as `BoostExpiryScheduler`; entitlement is already correct
  pre-downgrade via `effectiveTier`).
- **Future port**: `dealer.application.port.PaymentProvider` defined with a single
  `confirmPayment(reference)` shape but **no adapter yet** — documented as intentionally
  unimplemented until a Syria-viable provider is chosen (OCP: adding one later is a new
  adapter, not a redesign).
- **Tests**: unit (expiry boundaries with a mutable clock), bulk-downgrade test, integration
  for the expired-tier quota fallback.
- **Docs**: new `docs/monetization.md`.
- **Size**: M.

### 11. Boost credits — ✅ shipped 2026-07-16

- **Migration** `V17__boost_credits.sql`: `boost_credits INT NOT NULL DEFAULT 0` (with a
  non-negative check) plus `boost_credits_granted_at` on dealers; tier grants (BASIC +2/month,
  PREMIUM +10/month) applied by the subscription scheduler once per 30-day window.
- **Application**: `listing.application.BoostPolicy` (pure domain rules: credit available,
  listing active, not already boosted — a stale boost flag past its expiry does not block)
  consulted by `ListingCommandService.boost`; decrement under the existing
  `findByIdForUpdate` pessimistic lock. Exhausted credits → `PAYMENT_REQUIRED`.
  `POST /api/admin/dealers/{id}/boost-credits` grants credits after manual sales;
  `GET /api/dealers/me` exposes `boostCredits` (and `subscriptionExpiresAt`).
- **Tests**: unit (policy matrix with a mutable clock), lock-protected decrement and
  exhaustion integration tests, bulk monthly-grant test.
- **Size**: M.

---

## Phase 4 — Product polish and operations

### 12. Image reordering — ✅ shipped 2026-07-16

- **Web**: `PUT /api/listings/{listingId}/images/order` with `@NotEmpty List<Long>` (capped at
  the 10-image maximum); service verifies ownership under the listing lock and that the id set
  matches the listing's images exactly (missing, foreign, and duplicate ids → 400), then rewrites
  `sortOrder` transactionally and returns the images in their new order. No migration needed.
- **Size**: S.

### 13. Message push notifications

- **Port**: `messaging.application.port.PushNotifier` (`notifyNewMessage(recipientId, preview)`),
  called after commit from `ConversationService` (same after-commit pattern as image cleanup).
- **Adapter**: `messaging.infrastructure.push.FcmPushNotifier` + device-token registration
  (`POST /api/devices`, entity + `V18__device_tokens.sql`). **Risk**: FCM reachability from
  Syria must be tested on real devices before investing here; the port keeps the fallback
  (polling) unchanged if FCM proves unusable.
- **Size**: L, and deliberately last among product features because of the delivery risk.

### 14. API documentation and ops hardening — ✅ shipped 2026-07-16

- `springdoc-openapi` 3.0.3 for generated docs (`/v3/api-docs`, `/swagger-ui.html`);
  anonymously readable outside prod, fully disabled by the prod profile
  (`application-prod.yml`). Security test locks the anonymous-read rule.
- `server.forward-headers-strategy=framework` + `docs/PRODUCTION.md` proxy section (real
  client IPs for rate limiting behind a proxy; HSTS/TLS terminated at the proxy; backend
  port must not be internet-reachable directly).
- CI: `.github/workflows/ci.yml` runs `./mvnw test` against a Postgres 16 service container
  on push/PR; `.github/dependabot.yml` opens weekly Maven and Actions update PRs.
- **Size**: S.

---

## Suggested order and rationale

| # | Feature | Why this position |
|---|---------|-------------------|
| 1 | Code channel | Prerequisite for 2, 3 (Google fallback), 7 |
| 2 | Password reset | Highest-impact user-facing gap |
| 3 | Change/set password | Small; unlocks Google-account fallback login |
| 4 | Refresh + revocation | Security backbone; wanted by 2, 5 |
| 5 | Account deletion | Play Store submission blocker |
| 6 | Login throttling | Small, closes the shared-IP gap |
| 7 | Contact verification | Needs 1; feeds trust story |
| 8 | Roles + admin | Prerequisite for 9, 10, 11 |
| 9 | Reports | Completes moderation loop |
| 10 | Subscriptions | Revenue; needs admin |
| 11 | Boost credits | Revenue; needs 10 |
| 12 | Image reorder | Quick win, any time |
| 13 | Push | After FCM feasibility check |
| 14 | Docs/ops | Continuous; finalize before launch |

Each feature ships as its own branch and PR with the conventions checklist satisfied. When a
feature changes the auth contract (4 especially), the Flutter client work is scheduled in the
same session so the backend never runs ahead of the app in a breaking way.
