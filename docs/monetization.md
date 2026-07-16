# Monetization: subscriptions and manual payments

Feature 10 makes subscription entitlement first-class while keeping the payment rail
out-of-band, because payments in this market are realistically manual (cash, hawala,
mobile-wallet transfer). The design goal: activating a paid tier is one admin call,
and a real payment provider can be added later without redesign.

## Tiers

| Tier | Active-listing limit | Monthly boost credits |
| --- | --- | --- |
| `FREE` | 5 | 0 |
| `BASIC` | 30 | 2 |
| `PREMIUM` | unlimited | 10 |

Tiers are defined in `SubscriptionTier`; limits are enforced at listing creation.

## Entitlement model

- `dealers.subscription_expires_at` (V16, nullable) carries the paid-tier expiry.
  `NULL` means no expiry: normal for `FREE`, an admin-granted indefinite subscription
  for paid tiers.
- `SubscriptionService.effectiveTier(dealer)` is the **single entitlement authority**:
  it returns `FREE` for a paid tier whose expiry has passed, even before the row is
  downgraded. Quota and feature gates must consult it instead of reading the stored
  enum (`ListingCommandService` does this for the active-listing quota).
- `SubscriptionExpiryScheduler` (interval
  `dealer.subscription.expiry-check-interval-ms`, default 60 s) bulk-downgrades
  expired rows to `FREE` and clears the expiry, keeping the stored column honest for
  profile responses and reporting.

## Manual payment flow

1. The dealer pays out-of-band (cash, hawala office, Syriatel Cash transfer) and
   sends the operator proof plus an agreed reference.
2. An administrator confirms receipt and activates the tier:

   `PUT /api/admin/dealers/{dealerId}/subscription`
   ```json
   { "tier": "BASIC", "expiresAt": "2026-08-16T00:00:00Z" }
   ```

   - Requires `ROLE_ADMIN`; responds `204 No Content`.
   - `expiresAt` must be in the future; omit it for an indefinite grant.
   - `{"tier": "FREE"}` (no expiry allowed) downgrades immediately.
3. When the expiry passes, the scheduler downgrades the account and the quota gate
   treats the dealer as `FREE` from the first request after expiry.

Denominate prices in USD and accept SYP at the day's rate; the backend stores no
prices for subscriptions — pricing is an operator decision communicated in the app.

## Boost credits

Boosting a listing (`POST /api/listings/{id}/boost`, seven days of priority placement)
now consumes one credit from the owner's balance (`dealers.boost_credits`, V17).

- **Rules** (`listing.application.BoostPolicy`): the listing must be active, must not
  already carry an unexpired boost (`409 Conflict`), and the owner needs at least one
  credit — otherwise `402 Payment Required`. The decrement runs under the same
  pessimistic dealer-row lock as the listing quota, so a final credit can never be
  spent twice.
- **Monthly grants**: the subscription scheduler applies each paid tier's grant once
  per 30-day window to unexpired dealers (`boost_credits_granted_at` prevents
  double-granting; check interval `dealer.subscription.boost-grant-check-interval-ms`,
  default 1 h). Credits already granted survive a later downgrade — dealers keep what
  they were given.
- **Manual sales**: `POST /api/admin/dealers/{dealerId}/boost-credits` with
  `{"credits": N}` (1–1000) adds credits after an out-of-band payment, mirroring the
  subscription flow.
- The dealer's balance is visible in `GET /api/dealers/me` as `boostCredits`.

## Future payment provider

`dealer.application.port.PaymentProvider` (`confirmPayment(reference)`) is defined but
**intentionally has no adapter**. No Syria-viable programmatic rail exists today
(no card acquiring, no PSPs; wallet merchant APIs unavailable). When one appears, it
plugs in as an infrastructure adapter that confirms the reference and calls
`SubscriptionService.updateSubscription` — the same activation path the admin endpoint
uses. Do not build speculative provider code before a concrete rail is chosen.

## Postman

Run requests 82 (admin login) and 91–92: grant Dealer B a `BASIC` tier with a 30-day
expiry, then verify a `FREE` grant with an expiry is rejected.
