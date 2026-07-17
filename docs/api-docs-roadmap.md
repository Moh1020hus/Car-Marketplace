# API documentation (Swagger) and Flutter client roadmap

This roadmap takes the springdoc setup shipped in backend feature 14 (bare auto-generated docs
at `/v3/api-docs` + `/swagger-ui.html`) to a **fully documented OpenAPI contract for all 44
endpoints**, then uses that contract to close the gap between the backend and the Flutter app.
Features are built **one at a time**, each on its own branch, following the same conventions as
`docs/backend-roadmap.md` (hexagonal slices, `ArchitectureTests`/`DocumentationTests` green,
full suite passing before merge).

## Current state (2026-07-17)

- `springdoc-openapi-starter-webmvc-ui` 3.0.3 is installed; docs are anonymously readable
  outside prod and fully disabled by the prod profile (locked by a security test).
- **Zero** swagger annotations exist. The generated spec today has no summaries, no error
  responses, no security scheme, no tags — every operation is a bare method signature.
- The Flutter app consumes 34 of 44 endpoints. Not consumed: `POST /api/auth/google/link`,
  `POST /api/listings/{id}/reports`, and all 8 `/api/admin/**` endpoints.

## Endpoint inventory

The complete surface to document, grouped by the OpenAPI tag each controller will carry.
Auth column: ⚪ public (`permitAll`), 🔒 authenticated, 🛡 admin role. Flutter column: ✅
consumed today, ❌ missing.

| Tag | Endpoint | Auth | Flutter |
|-----|----------|------|---------|
| Auth | `POST /api/auth/login` | ⚪ | ✅ |
| Auth | `POST /api/auth/refresh` | ⚪ | ✅ |
| Auth | `POST /api/auth/logout` | 🔒 | ✅ |
| Auth | `POST /api/auth/google` | ⚪ | ✅ (blocked on Google Cloud setup) |
| Auth | `POST /api/auth/google/link` | 🔒 | ❌ |
| Auth | `POST /api/auth/email-verification/request` | ⚪ | ✅ |
| Auth | `POST /api/auth/email-verification/confirm` | ⚪ | ✅ |
| Auth | `POST /api/auth/password/forgot` | ⚪ | ✅ |
| Auth | `POST /api/auth/password/reset` | ⚪ | ✅ |
| Dealers | `POST /api/dealers` (register) | ⚪ | ✅ |
| Dealers | `GET /api/dealers/{id}` | ⚪ | ✅ |
| Dealers | `GET /api/dealers/me` | 🔒 | ✅ |
| Dealers | `PUT /api/dealers/me` | 🔒 | ✅ |
| Dealers | `PUT /api/dealers/me/password` | 🔒 | ✅ |
| Dealers | `DELETE /api/dealers/me` | 🔒 | ✅ |
| Listings | `GET /api/listings` (search) | ⚪ | ✅ |
| Listings | `GET /api/listings/recommended` | 🔒 | ✅ |
| Listings | `GET /api/listings/mine` | 🔒 | ✅ |
| Listings | `GET /api/listings/{id}` | ⚪ | ✅ |
| Listings | `POST /api/listings` | 🔒 | ✅ |
| Listings | `PUT /api/listings/{id}` | 🔒 | ✅ |
| Listings | `POST /api/listings/{id}/mark-sold` | 🔒 | ✅ |
| Listings | `POST /api/listings/{id}/boost` | 🔒 | ✅ |
| Listings | `DELETE /api/listings/{id}` | 🔒 | ✅ |
| Listing Images | `GET /api/listings/{listingId}/images` | ⚪ | ✅ |
| Listing Images | `POST /api/listings/{listingId}/images` (multipart) | 🔒 | ✅ |
| Listing Images | `PUT /api/listings/{listingId}/images/order` | 🔒 | ✅ |
| Listing Images | `DELETE /api/listings/{listingId}/images/{imageId}` | 🔒 | ✅ |
| Listing Reports | `POST /api/listings/{listingId}/reports` | 🔒 | ❌ |
| Saved Listings | `GET /api/saved-listings` | 🔒 | ✅ |
| Saved Listings | `POST /api/saved-listings/{listingId}` | 🔒 | ✅ |
| Saved Listings | `DELETE /api/saved-listings/{listingId}` | 🔒 | ✅ |
| Messaging | `POST /api/listings/{listingId}/conversations` | 🔒 | ✅ |
| Messaging | `GET /api/conversations` | 🔒 | ✅ |
| Messaging | `GET /api/conversations/{id}/messages` | 🔒 | ✅ |
| Messaging | `POST /api/conversations/{id}/messages` | 🔒 | ✅ |
| Admin | `POST /api/admin/listings/{listingId}/remove` | 🛡 | ❌ |
| Admin | `GET /api/admin/reports?status=` | 🛡 | ❌ |
| Admin | `POST /api/admin/reports/{reportId}/resolve` | 🛡 | ❌ |
| Admin | `POST /api/admin/reports/{reportId}/dismiss` | 🛡 | ❌ |
| Admin | `POST /api/admin/dealers/{dealerId}/ban` | 🛡 | ❌ |
| Admin | `POST /api/admin/dealers/{dealerId}/unban` | 🛡 | ❌ |
| Admin | `PUT /api/admin/dealers/{dealerId}/subscription` | 🛡 | ❌ |
| Admin | `POST /api/admin/dealers/{dealerId}/boost-credits` | 🛡 | ❌ |

## Conventions that apply to every feature

1. **Annotation style** — `@Tag` on the controller class; on every handler an `@Operation`
   with `summary` (one line) and `description` (behavior, side effects, rate-limit rule);
   repeatable `@ApiResponse` annotations for each distinct status the endpoint can return.
   **Never use the `@ApiResponses({ ... })` container form** — the array braces between the
   Javadoc and the method signature break `DocumentationTests.hasAdjacentJavadoc`, which
   rejects `{`/`}`/`;` between a method's Javadoc and its declaration. The repeatable form
   (`@ApiResponse` stacked directly) contains only parentheses and quoted strings, which pass.
2. **Security markers** — authenticated endpoints carry
   `@SecurityRequirement(name = "bearerAuth")`; public endpoints carry nothing (the global
   config registers no default requirement, so absence = public). Admin endpoints additionally
   say "Requires ADMIN role" in the description. The spec must mirror `SecurityConfig`
   exactly — the coverage test (feature 8) enforces this mechanically.
3. **Error documentation** — every `@ApiResponse` for an error status references the shared
   `ApiError` schema and names the machine-readable `code` values the endpoint can produce
   (`UNAUTHORIZED`, `EMAIL_NOT_VERIFIED`, `VALIDATION_FAILED`, …). No prose-only errors.
4. **Schemas** — request records (already in `feature.web`) and response records
   (`feature.application`) get `@Schema(description = ...)` on fields whose meaning is not
   obvious from the name; constraints (`@Size`, `@NotBlank`) are picked up by springdoc
   automatically and are **not** duplicated in prose. `swagger-annotations` is a
   compile-time-only, framework-neutral dependency, so application-layer records may carry
   `@Schema` without violating the hexagonal rules — confirm `ArchitectureTests` stays green
   in feature 1 before relying on this everywhere.
5. **Javadoc stays authoritative** — `DocumentationTests` still requires Javadoc on every
   method; `@Operation` text may repeat it but never replace it. Keep both short.
6. **Language** — spec text is English (the spec is a developer artifact; the app's Arabic
   localization lives in Flutter `l10n`).
7. **No behavior changes** — parts 1–3 are documentation-only: no controller logic, no
   `SecurityConfig` entries, no migrations. Any mismatch discovered between actual behavior
   and what should be documented is fixed in its own separate branch first.
8. **Definition of done** — full suite green (`.\mvnw.cmd test`), Swagger UI visually checked
   for the touched tag, and (once feature 9 lands) the exported `docs/openapi.json` diff
   reviewed and committed with the change.

---

## Part 1 — Spec foundation (backend)

### 1. OpenAPI configuration bean

The skeleton everything else hangs on.

- **Config** `config/OpenApiConfig`: an `OpenAPI` bean with API `info` (title
  "Souq Sayarat API", version pulled from the build, short description of the marketplace),
  the `bearerAuth` HTTP bearer-JWT `SecurityScheme`, and the ordered tag list from the
  inventory above (8 tags) so Swagger UI groups controllers deliberately instead of
  alphabetically.
- **Global responses** via an `OperationCustomizer`: every operation automatically documents
  `429` (rate limit, with `Retry-After`/`X-RateLimit-*` headers) and `500`; every operation
  carrying `bearerAuth` automatically documents `401`. Slice passes then only add what is
  endpoint-specific (400/403/404/409/402/413).
- **Verify**: `ArchitectureTests` accepts `io.swagger.v3.oas.annotations` imports in `web`
  and `application` packages (add an explicit allowance if a rule fires).
- **Tests**: a `contract/OpenApiConfigTests` MockMvc test asserting `/v3/api-docs` exposes
  the info block, the `bearerAuth` scheme, and all 8 tags.
- **Size**: S.

### 2. Error schema documentation

- **Schema**: `@Schema` on `ApiError` and its fields (`code`, `message`, `fields`,
  `requestId`, `timestamp`), with `code` documented as the stable machine-readable contract
  (the `ErrorType` names plus `VALIDATION_FAILED`); example object included.
- **Docs**: a short "Error contract" section in `docs/backend-architecture.md` linking
  `ErrorType` → HTTP status → when Flutter shows which localized message
  (`mobile/lib/l10n/api_error_messages.dart` already keys off `code`).
- **Size**: S.

---

## Part 2 — Annotate every slice (backend)

One branch per feature; each applies conventions 1–5 to its controllers and finishes with the
corresponding Swagger UI tag fully readable.

### 3. Auth slice (9 endpoints)

`AuthController`, `EmailVerificationController`, `PasswordResetController` — the subtlest
contracts, done first while attention is fresh:

- Login: 200 token pair, 401 uniform (deliberately covers bad credentials *and* throttling —
  document that no lockout oracle exists), 403 `EMAIL_NOT_VERIFIED`.
- Refresh: rotation semantics + family-revocation on reuse (document that a reused token
  invalidates the whole session family).
- Google/`google/link`: which Google claims are trusted, 409 on already-linked.
- Forgot/reset + email verification: enumeration-safe responses (always 2xx on request),
  code expiry (15 min) and 5-attempt budget in the description; `authentication` rate-limit
  rule called out.
- **Size**: M.

### 4. Dealers slice (6 endpoints)

`DealerController`, `DealerPasswordController`, `AccountDeletionController`:

- Register: 201 with `verificationRequired`, no token (matches `ApiContractTests`); 409 on
  duplicate email.
- `GET /me`: document `boostCredits`, `subscriptionExpiresAt`, `role`, `emailVerified`
  fields and that `passwordHash`/`googleSub` are never serialized.
- Password change: local-vs-Google first-password rules; delete: re-auth body variants
  (password or fresh Google ID token) and the cascade consequences (listings, images,
  conversations, saved listings all removed).
- **Size**: S.

### 5. Listings + images + reports slices (14 endpoints)

`ListingController`, `ListingImageController`, `ListingReportController`:

- Search: all 13 filter params described (enums render their values automatically), page/size
  caps, sort behavior (boosted first), and that authenticated searches feed recommendations.
- Create/update: quota errors (`PAYMENT_REQUIRED` on tier quota), ownership 403s;
  boost: credit decrement, `PAYMENT_REQUIRED` on exhaustion; mark-sold/delete lifecycle.
- Images: multipart request schema (`@RequestBody` content `multipart/form-data` with the
  file part named), 10-image cap, `PAYLOAD_TOO_LARGE`, order-rewrite 400 cases (missing,
  foreign, duplicate ids).
- Reports: reason enum, one-report-per-dealer 409, message rate-limit rule.
- **Size**: M.

### 6. Saved + messaging slices (7 endpoints)

`SavedListingController`, `ListingConversationController`, `ConversationController`:

- Saved: idempotency of save/unsave documented explicitly.
- Conversations: buyer-initiates rule (`POST /listings/{id}/conversations`), the
  no-self-conversation 400, participant-only 403 on message read/send, message length bound.
- **Size**: S.

### 7. Admin slice (8 endpoints)

`AdminListingController`, `AdminDealerController`, `AdminReportController`:

- Every operation: "Requires ADMIN role" + 403 for dealers; ban/unban semantics (banned
  dealers fail at the JWT filter); subscription rules (FREE never carries expiry, paid expiry
  must be future-dated); boost-credit grants; report resolve-vs-dismiss (resolve triggers
  takedown).
- **Size**: S.

---

## Part 3 — Enforcement and export (backend)

### 8. OpenAPI coverage test

Documentation that cannot rot. New `contract/OpenApiCoverageTests` (MockMvc, parses the live
`/v3/api-docs` JSON):

- Every operation has a non-blank `summary`, belongs to one of the 8 registered tags, and
  documents at least one 4xx response.
- Every operation's `bearerAuth` requirement **matches `SecurityConfig`**: the test carries
  the expected public-endpoint set (mirroring `ApiSecurityIntegrationTests`) and fails on
  drift in either direction — an undocumented lockdown or an unmarked public endpoint.
- Total operation count is asserted (44 today) so a new endpoint cannot merge without
  documentation — same enforcement philosophy as `DocumentationTests`.
- **Size**: S.

### 9. Spec export + Postman regeneration

Makes the contract a versioned artifact the Flutter work can build on, and survives the prod
profile disabling the live endpoints.

- **Export**: a test-profile `@SpringBootTest` (`contract/OpenApiSnapshotTests`) fetches
  `/v3/api-docs`, pretty-prints it, and compares it to a committed `docs/openapi.json` —
  failing with a "re-export and review the diff" message when stale, and writing the fresh
  copy to `target/` for easy promotion. No new Maven plugin or lifecycle phase; CI (which
  already runs the suite against Postgres) enforces freshness automatically.
- **Postman**: regenerate/import `postman/souq-sayarat-api.postman_collection.json` from
  `docs/openapi.json` so the collection stops drifting by hand; document the regeneration
  step in `docs/RUNNING.md`.
- **Size**: S.

---

## Part 4 — Typed Flutter client (mobile)

### 10. API service layer keyed to the spec

The app already has the right transport core (`ApiClient` with refresh rotation, request ids,
timeout, `ApiException`) and four services (`auth`, `password`, `email_verification`,
`saved_listings`) — but listings, images, messaging, and dealer-profile calls live as inline
path strings inside screens (`home_tab`, `search_screen`, `listing_detail_screen`,
`add_edit_listing_screen`, `my_listings_screen`, `inbox_screen`, `conversation_screen`).

- **Decision — hand-written services, not codegen**: `openapi-generator`'s Dart output would
  replace the battle-tested `ApiClient` (token rotation, multipart, `resolveMediaUrl`) with
  generated transport for only ~40 operations. Instead: one hand-written service per OpenAPI
  tag under `mobile/lib/api/services/` (`listing_service.dart`,
  `listing_image_service.dart`, `conversation_service.dart`, `report_service.dart`,
  `admin_service.dart`), each a thin typed wrapper over `ApiClient.instance` mirroring the
  spec's operations, parameters, and response models one-to-one.
- **Models**: fill `mobile/lib/models/` to match spec schemas (conversation, message,
  dealer profile, report reason enum) with `fromJson` factories; screens stop touching raw
  maps.
- **Migration**: move screens onto the services one screen per commit; no behavior change,
  existing widget tests (mock `http.Client` via `ApiClient.instance`) keep passing, plus new
  unit tests per service asserting path/method/body against the mock client.
- **Size**: L (mechanical but wide).

### 11. Spec-drift check in the Flutter suite

- A Dart test that loads `docs/openapi.json` (path via `--dart-define` or a copied fixture)
  and asserts every path+method the services exercise exists in the spec — the reverse
  direction of backend feature 8, closing the loop: backend tests prove the spec matches the
  server; this test proves the app matches the spec.
- **Size**: S.

---

## Part 5 — Close the Flutter endpoint gaps (mobile)

### 12. Listing reports UI

The only missing *dealer-facing* endpoint. `POST /api/listings/{listingId}/reports` via the
new `report_service.dart`:

- "Report listing" action on the listing detail screen (overflow menu), bottom sheet with the
  reason enum (SCAM, WRONG_INFO, SOLD_ELSEWHERE, OTHER — localized labels), optional comment
  (500-char counter), disabled for the listing's owner.
- 409 (already reported) surfaced as a friendly "already reported" state, not an error.
- **Size**: S.

### 13. Google account linking

`POST /api/auth/google/link` from account settings ("Link Google account" row, shown for
local accounts without a linked Google identity; 409 → "already linked to another account").
**Blocked** on the same Google Cloud console setup as Google sign-in — build it in the same
session as the sign-in flow once that unblocks.

- **Size**: S (blocked).

### 14. Admin panel in the app

The 8 `/api/admin/**` endpoints need *some* client; building it into the Flutter app (rather
than Postman-forever) gives moderation-on-the-go with the existing auth stack:

- **Gate**: decode the `role` claim in `ApiClient` (alongside the existing `sub` decode);
  an "Admin" section appears on the account tab only for `ROLE_ADMIN`.
- **Screens** via `admin_service.dart`: reports queue (`status=OPEN` list → detail with the
  reported listing → resolve/dismiss), dealer actions (ban/unban with confirmation,
  subscription tier+expiry form, boost-credit grant), listing takedown from the report
  detail. Plain Material forms — this is an internal tool; no UX-roadmap polish required.
- **Tests**: widget tests for role gating (dealer never sees the entry point) and one flow
  test per screen against the mock client.
- **Size**: L. Last: it depends on 10, and nothing else depends on it.

---

## Suggested order and rationale

| # | Feature | Why this position |
|---|---------|-------------------|
| 1 | OpenAPI config bean | Everything hangs off the scheme/tags/global responses |
| 2 | Error schema | Shared by every slice pass |
| 3 | Auth slice | Subtlest contracts; sets the annotation example |
| 4 | Dealers slice | Small; completes the account story |
| 5 | Listings slices | Largest tag; core product surface |
| 6 | Saved + messaging | Small; finishes dealer-facing surface |
| 7 | Admin slice | Completes 44/44 coverage |
| 8 | Coverage test | Locks parts 1–2 against rot; count = 44 |
| 9 | Spec export | Produces the versioned contract Flutter builds on |
| 10 | Flutter service layer | Depends on 9; unblocks 12–14 |
| 11 | Flutter drift check | Cheap once 9 + 10 exist |
| 12 | Reports UI | Small win; completes dealer-facing API usage |
| 13 | Google link | Blocked externally (Google Cloud setup) |
| 14 | Admin panel | Largest Flutter piece; needs 10 only |

Parts 1–3 are pure backend documentation and can ship quickly back-to-back (no migrations, no
behavior changes, low review risk). Part 4 is where the payoff lands: after feature 9 the
committed `docs/openapi.json` is the single source of truth, enforced from both sides — the
backend suite proves the spec matches the server, the Flutter suite proves the app matches
the spec.
