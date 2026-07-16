# Account lifecycle

This document tracks the account lifecycle flows as they ship from the roadmap
(`docs/backend-roadmap.md`). Delivery of one-time codes is described in
`docs/notifications.md`.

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
`VerificationPurpose` so future email/phone verification (feature 7) can share the mechanism
if desired.

### Follow-ups scheduled on the roadmap

- Feature 4 (refresh tokens) will revoke all active refresh tokens when a reset succeeds.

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
