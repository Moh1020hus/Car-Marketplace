# Account lifecycle

This document tracks the account lifecycle flows as they ship from the roadmap
(`docs/backend-roadmap.md`). Delivery of one-time codes is described in
`docs/notifications.md`.

## Email verification for local registration (roadmap feature 7, email portion)

Every account created with an email and password must prove control of that
address before it receives an application token. Google-created accounts skip
this code because `GoogleTokenVerifier` already requires Google's signed
`email_verified=true` claim.

### Flow

1. `POST /api/dealers` creates the local dealer with `emailVerified=false`,
   stores the BCrypt password hash, sends an `EMAIL_VERIFICATION` code, and
   returns **201 Created** with `{ "dealer", "verificationRequired": true }`.
   It does **not** return a token.
2. `POST /api/auth/email-verification/request` with `{ "email" }` invalidates
   any older email-verification code and sends a new one. It always answers
   **204 No Content**, including for unknown, verified, and Google-only emails.
3. `POST /api/auth/email-verification/confirm` with `{ "email", "code" }`
   consumes a valid code, sets `emailVerified=true`, and answers **200 OK**
   with `{ "token": ... }`. This is the local account's first usable token.
4. `POST /api/auth/login` checks the password first. Correct credentials for
   an unverified local account answer **403** with the stable
   `EMAIL_NOT_VERIFIED` code; the Flutter client opens verification and
   requests a fresh code.

### Security properties

- The plaintext verification code is delivered once and only its BCrypt hash
  is stored.
- Codes expire after 15 minutes, are single-use, and allow at most 5 attempts.
- Registration, resend, confirmation, login, and password-reset requests share
  the strict anonymous authentication rate-limit budget.
- Successful password reset also marks the email verified because the same
  mailbox-control proof has completed.
- Migration `V11__dealer_email_verification.sql` marks pre-existing accounts
  verified to avoid locking out users created before this rule.

### Flutter behavior

The registration screen opens `EmailVerificationScreen` after account
creation. Confirmation saves the returned token and refreshes `/api/dealers/me`.
If a user leaves before confirming, a later password login receives
`EMAIL_NOT_VERIFIED`, reopens the same screen, and safely requests another code.

## Password reset (roadmap feature 2)

A dealer who forgot their password proves control of the account email with a one-time code.

### Flow

1. `POST /api/auth/password/forgot` `{ "email": ... }` — always answers **204 No Content**,
   whether or not the email is registered, so the endpoint cannot be used to enumerate
   accounts. When the email belongs to a local account, a 6-digit code is generated, its
   BCrypt hash is stored in `password_reset_codes`, and the plaintext code is delivered via
   the configured `VerificationCodeSender`. Any previous codes for the account are
   invalidated. Google-only accounts (no local password) are skipped silently.
2. `POST /api/auth/password/reset` `{ "email", "code", "newPassword" }` — verifies the code
   and replaces the password. Success answers **204 No Content**; every failure answers
   **401** with the same `"Invalid or expired verification code"` message.

### Security properties

- **No enumeration**: both endpoints behave identically for unknown emails; failures during
  confirmation never reveal which check failed.
- **Codes are hashed**: only a BCrypt hash is stored; a database leak does not expose codes.
- **Single use**: a consumed code is never valid again; requesting a new code invalidates
  earlier ones.
- **Bounded lifetime**: codes expire 15 minutes after issue.
- **Bounded guessing**: 5 verification attempts per code; the failed-attempt counter is
  persisted even though the request fails (the service transaction does not roll back on the
  uniform rejection). Both endpoints additionally share the strict `authentication`
  rate-limit budget per client.
- **Password rules**: the replacement password uses the same 8–72 character bounds as
  registration (BCrypt's 72-byte input limit).

### Data

`password_reset_codes` (migration `V10`): dealer FK (`ON DELETE CASCADE`), BCrypt code hash,
purpose, attempt counter, expiry, consumption timestamp. The `purpose` column reuses
`VerificationPurpose`; email verification already shares this table and future phone
verification can use the same mechanism.

## Sessions: access and refresh tokens (roadmap feature 4)

Every successful sign-in (`POST /api/auth/login`, `POST /api/auth/google`,
`POST /api/auth/email-verification/confirm`) returns a pair:

- `token` — a JWT access token, now short-lived (15 minutes by default).
- `refreshToken` — an opaque 256-bit token valid for 30 days, stored server-side only as a
  SHA-256 hash in `refresh_tokens` (migration `V12`).

`POST /api/auth/refresh` `{ "refreshToken" }` (public, metered under the authentication
rate-limit budget) exchanges a valid refresh token for a fresh pair and retires the old one.
Rotated tokens form a **family**; presenting an already-rotated token is treated as theft and
revokes the entire family, killing both the attacker's and the stale client's sessions. All
rotation failures return the same 401 `"Invalid refresh token"`.

`POST /api/auth/logout` `{ "refreshToken" }` (authenticated) revokes the presented session
family; unknown or foreign tokens are ignored silently so the endpoint stays idempotent and
cannot probe or revoke other accounts' sessions.

Sessions are revoked in bulk (`revokeAll`) on password reset and password change. The
Flutter client stores both tokens in secure storage, transparently refreshes once on a 401
and retries the request, and calls logout before clearing local state.

## Account deletion (roadmap feature 5)

`DELETE /api/dealers/me` (authenticated) permanently removes the account after **fresh
re-authentication** in the body:

- Local accounts send `{ "password" }`; a wrong or missing password returns 401 and deletes
  nothing.
- Google-only accounts send `{ "googleIdToken" }` — a fresh Google ID token whose subject
  must match the account's stored Google link.

On success (204) the dealer's listings are removed first (with after-commit deletion of their
stored images), then the dealer row is deleted. Dependent rows follow through database
`ON DELETE CASCADE`: saved listings, conversations where the dealer is buyer or seller and
their messages, search history, verification/reset codes, and refresh tokens (migrations V4,
V5, V7, V10, V12, and V13 for the dealer-scoped foreign keys). The service flushes and clears
the persistence context before deleting so no stale in-session reference to the dealer fails
the cascade.

Conversations the dealer participated in are deleted with the account — a deliberate product
choice; the counterpart loses that thread. The private profile response now includes
`hasPassword` so the client knows which re-authentication to request. The Flutter account tab
exposes deletion behind a confirmation dialog (Google Play requires an in-app deletion path).

## Password login throttling (roadmap feature 6)

Password login now has two independent defenses:

- The existing anonymous-IP authentication budget limits request volume and returns an
  explicit `429 RATE_LIMITED`.
- `LoginAttemptService` tracks consecutive credential failures by lower-cased email, including
  unknown addresses. The first five attempts are evaluated normally; after the fifth failure,
  retry delays grow from 30 seconds to 1, 2, 4, and 8 minutes, capped at 15 minutes.

While an account key is delayed, `POST /api/auth/login` returns the exact same
`401 UNAUTHORIZED` / `"Invalid credentials"` response as a bad email or password. It does not
return a lockout flag or retry duration, so the brake cannot be used as an account-state oracle.
A successful password login removes the failure history. Correct credentials for an unverified
email still return `EMAIL_NOT_VERIFIED` and are not counted as a credential failure.

The counter is dependency-free and process-local. Inactive entries reset after 24 hours and are
periodically removed; an application restart also clears them. Before running multiple backend
replicas, move this account-keyed state and the IP limiter to a shared gateway or Redis store.

### Follow-ups scheduled on the roadmap

- Feature 7 still has phone verification pending; email verification is already shipped.

## Change password and first password (roadmap feature 3)

`PUT /api/dealers/me/password` (authenticated) with
`{ "currentPassword", "newPassword" }` answers **204 No Content** on success.

- **Local accounts** must present their correct current password; a wrong or missing value
  answers **401** `"Current password is incorrect"` and leaves the stored hash untouched.
- **Google-created accounts** (no local password yet) omit `currentPassword` and set their
  first password directly. This is the deliberate fallback sign-in for the Syrian market:
  once set, the account can use `POST /api/auth/login` even when Google is unreachable —
  and from then on it behaves like a local account (current password required, reset flow
  available).
- The new password uses the same 8–72 character bounds as registration.
- Feature 4 will revoke refresh tokens on every successful change.

Handled by `dealer.application.PasswordChangeService` (kept separate from `DealerService`
so registration/profile and credential concerns stay single-purpose) through the shared
`PasswordHasher` port.
