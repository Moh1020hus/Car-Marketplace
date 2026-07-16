# Moderation and administrator access

Feature 8 adds database-backed roles and moderation controls. Every account starts
as `DEALER`; only accounts promoted to `ADMIN` can call `/api/admin/**`.

## Bootstrap the first administrator

1. Register and verify a normal account.
2. Set `ADMIN_BOOTSTRAP_EMAIL` to that account's email.
3. Restart the backend. Startup promotes the existing account idempotently.
4. Sign in again to receive an access token with the `ADMIN` role.
5. Clear the variable if desired; the database role remains `ADMIN`.

For Docker Compose, place the value in `.env`, then rebuild or restart the app
service. Promotion intentionally fails startup when the configured account does not
exist, preventing a silently missing administrator. An access token issued before
promotion is rejected because its role no longer matches the database; sign in again.

Keep administrator credentials out of source control and do not use an administrator
account for ordinary marketplace activity.

## Endpoints

| Action | Method and path | Result |
| --- | --- | --- |
| Remove a listing | `POST /api/admin/listings/{listingId}/remove` | `204 No Content` |
| Ban a dealer | `POST /api/admin/dealers/{dealerId}/ban` | `204 No Content` |
| Unban a dealer | `POST /api/admin/dealers/{dealerId}/unban` | `204 No Content` |

All endpoints require a current bearer token with `ROLE_ADMIN`. A normal dealer
receives `403 Forbidden`; missing or invalid authentication receives `401 Unauthorized`.

## Moderation behavior

- Removing a listing changes its status to `REMOVED`, clears any active boost, and
  makes public listing detail return `404`. There is currently no restore endpoint.
- Banning a dealer records `banned_at` and revokes every refresh-token session.
  Authentication checks the current database record on every request, so already-issued
  access tokens stop working immediately.
- Password and Google login for a banned dealer return the same `401 Invalid credentials`
  response used for ordinary authentication failure, avoiding account-status disclosure.
- Unbanning permits a fresh login but does not restore revoked refresh tokens.
- Administrator accounts cannot be banned through the moderation API.

## Postman

Set the collection variables `adminEmail` and `adminPassword`, then run requests
82 through 85. The login request stores `adminToken`; the following requests remove
`editListingId`, ban Dealer B, and unban Dealer B.
