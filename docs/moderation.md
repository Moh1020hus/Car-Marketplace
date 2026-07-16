# Moderation and administrator access

Feature 8 adds database-backed roles and moderation controls. Every account starts
as `DEALER`; only accounts promoted to `ADMIN` can call `/api/admin/**`.
Feature 9 adds listing reports: dealers flag suspicious listings and administrators
review the queue.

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
| List reports | `GET /api/admin/reports?status=OPEN&page=0&size=20` | `200` report page |
| Resolve a report | `POST /api/admin/reports/{reportId}/resolve` | `204 No Content` |
| Dismiss a report | `POST /api/admin/reports/{reportId}/dismiss` | `204 No Content` |
| Set a subscription | `PUT /api/admin/dealers/{dealerId}/subscription` | `204 No Content` (see `docs/monetization.md`) |
| Grant boost credits | `POST /api/admin/dealers/{dealerId}/boost-credits` | `204 No Content` (see `docs/monetization.md`) |

All endpoints require a current bearer token with `ROLE_ADMIN`. A normal dealer
receives `403 Forbidden`; missing or invalid authentication receives `401 Unauthorized`.

## Listing reports

Any authenticated dealer can report another dealer's listing:

- `POST /api/listings/{listingId}/reports` with `{"reason": "...", "comment": "..."}`
  returns `201` and the stored report. `reason` is one of `SCAM`, `WRONG_INFO`,
  `SOLD_ELSEWHERE`, or `OTHER`; `comment` is optional and capped at 500 characters.
- Each dealer may report a given listing once (`409 Conflict` on repeats; enforced
  by a database unique constraint as well as the service check).
- Reporting your own listing returns `400 Bad Request`.
- Report submission shares the messaging rate-limit budget, keeping report spam
  bounded per account.

Reports open in status `OPEN` and are reviewed by administrators exactly once:

- **Resolve** confirms the report is valid: the report becomes `RESOLVED` and the
  listing is taken down through the same path as the direct admin removal (status
  `REMOVED`, boost cleared, public detail `404`).
- **Dismiss** closes the report as invalid (`DISMISSED`) without touching the listing.
- Reviewing an already-reviewed report returns `409 Conflict`.

Reports are deleted with their listing or reporter (`ON DELETE CASCADE`), so account
deletion and listing deletion leave no orphaned rows.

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
82 through 90. The login request stores `adminToken`; the following requests remove
`editListingId`, ban Dealer B, unban Dealer B, file a report as Dealer B (duplicate
rejected), list the open queue, and resolve the report (second resolve rejected).
