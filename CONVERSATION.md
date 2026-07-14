# Conversation Summary: Souq Sayarat (Syrian Car Marketplace)

## Project Overview

**Souq Sayarat** — an AutoScout24-style car classifieds marketplace for the Syrian market, built as a **new, separate project** from the pre-existing "Sanaa'" repo (`syria-marketplace`, a Go-based repair-service marketplace — untouched throughout this conversation).

- **Path**: `C:\Users\moham\souq-sayarat`
- **Stack**: Spring Boot 4.1.0, Java 17, Maven, PostgreSQL 16, MinIO (S3-compatible object storage), Spring Security 7 (JWT), Flyway
- **Monetization model**: dealer subscription tiers (FREE/BASIC/PREMIUM listing quotas) + boosted/featured listings — established in the very first message of this conversation, before any code existed.

---

## Timeline

### 1. Scaffolding
Started as a question about which Spring Boot version to use for profit/commercial use (answer: licensing is irrelevant — Apache 2.0, free for commercial use regardless of version; the real question was business model, not framework). Scaffolded via the live Spring Initializr API, which revealed the actual current stable release was **Spring Boot 4.1.0** (not 3.3.x as initially assumed — Boot 4 had already shipped by this point in 2026). Built out:
- `Dealer` entity + `SubscriptionTier` enum (FREE=5 listings, BASIC=30, PREMIUM=unlimited)
- `Listing` entity + JPA Specifications for filtered search
- Quota enforcement (`402 Payment Required` past tier cap)
- Flyway migration, placeholder Basic auth

### 2. JWT Auth, Docker, Postman
Replaced placeholder Basic auth with per-dealer JWT (BCrypt password hashing, `DealerPrincipal`, `JwtAuthenticationFilter`). Closed a real security gap along the way: listing creation originally accepted a client-supplied `dealerId`, letting any caller create listings under any dealer's account — fixed to derive the dealer from the authenticated JWT. Added `docker-compose.yml` for Postgres. Built a 19-step Postman collection covering the full flow.

### 3. Running It for Real — the Flyway Bug
First `./mvnw spring-boot:run` failed: `SchemaManagementException: Schema validation: missing table [dealers]`. Root cause: **Spring Boot 4 split its monolithic `spring-boot-autoconfigure` jar into per-technology modules** — having raw `flyway-core` on the classpath no longer triggers Flyway autoconfiguration. Confirmed via jar inspection (`FlywayAutoConfiguration` class present in Boot 3.x jars, absent from 4.1.0 jars) and a web search. Fixed by swapping to `spring-boot-starter-flyway`.

### 4. The Security Status-Code Masking Bug
Walked through Postman in the VS Code extension; a full run showed **5 failures**, all on tests expecting non-2xx codes (409, 401, 402, 404) but getting a blanket `403`. Root cause, found by enabling Spring Security DEBUG logging on a scratch instance: **`/error` wasn't in the `permitAll` list**. Any error (bad input, duplicate email, quota exceeded, not found) triggers an internal forward to `/error` as a *new anonymous request*, which then got denied by Spring Security's default handling — overwriting the real status code with `403` before it ever reached the client. A second, related bug: no `AuthenticationEntryPoint` was configured, so genuinely unauthenticated requests got Security's default `403` instead of `401`. Fixed both; verified all 5 scenarios directly via curl before touching Postman again.

**A process-management lesson**: after fixing this, the user re-ran Postman and got the *exact same failures* — turned out the running server process had never been restarted, so it was still serving pre-fix bytecode. Diagnosed via Plan Mode (git diff confirmed the fix was on disk; `netstat` + `wmic` confirmed the listening process's start time predated the fix). Since then, every code change in this conversation was followed by an explicit process restart before retesting.

### 5. Feature Q&A → Saved Listings
After confirming the full Postman suite passed, walked through what the backend actually does. User asked about city/area search (already existed via `?city=` query param, no new code needed) and whether users could save/favorite listings (didn't exist). Clarified the product model: **every account is both a dealer and a buyer** — no separate buyer entity, `Dealer` stays as the one account type. Built `POST/DELETE/GET /api/saved-listings` (idempotent save, paginated list).

Hit and fixed a real bug immediately: listing saved listings threw `500` (`LazyInitializationException`) because the repository call's Hibernate session closed before the response-mapping step tried to read the lazily-loaded `Listing` fields. Fixed with a `JOIN FETCH` query instead of relying on transaction-boundary timing (also avoids N+1).

### 6. Image Upload
User asked "what other features to add" — recommended image upload as highest priority (a car listing with no photo isn't very usable). Implemented via **MinIO** (S3-compatible, added to `docker-compose.yml`, no cloud account needed) and the **AWS SDK v2 S3 client** pointed at it via endpoint override — same client code works against a real provider (Hetzner/Contabo/AWS) later via config change only. Bucket auto-created on startup with a public-read policy. `POST/GET/DELETE /api/listings/{id}/images` (owner-only upload/delete, public gallery, JPEG/PNG/WebP, 5MB cap, 10 images/listing max). `ListingResponse` gained `coverImageUrl`, computed via a batched query to avoid both N+1 and the classic Hibernate collection-fetch-plus-pagination trap.

(User separately asked whether any of this costs money: no — everything runs against local MinIO in Docker, zero AWS account involved. Cost only enters the picture if `storage.s3.endpoint` is later pointed at a real provider.)

### 7. Edit Listings
`PUT /api/listings/{id}`, owner-only, reuses the same validation as creation. Editing is blocked once a listing leaves `ACTIVE` status (`409`) so a sold listing can't be quietly rewritten. Postman edit tests needed their own dedicated dealer — reusing Dealer A (whose FREE-tier quota was already exhausted by earlier quota tests) would have produced a misleading `402` instead of testing what was intended.

### 8. Delete & Boost
Two features requested together, committed together:
- **`DELETE /api/listings/{id}`** — owner-only, any status. Found a real Hibernate bug mid-implementation: deleting threw `TransientPropertyValueException` because `ListingImage` entities were still loaded in the persistence context referencing the listing being deleted — the DB's `ON DELETE CASCADE` isn't visible to Hibernate's in-memory consistency check. Fixed by explicitly deleting image rows before the parent delete. Caught a second, worse issue in the same pass: S3 objects were being deleted *before* the DB delete succeeded, so a failed transaction would leave orphaned image references. Fixed by deferring S3 cleanup to run only after the transaction actually commits (`TransactionSynchronizationManager.afterCommit`).
- **`POST /api/listings/{id}/boost`** — owner-only, ACTIVE-only (`409` on sold). Recognized proactively (not from a test failure) that setting `boosted=true` with no expiry mechanism would leave it boosted forever, since nothing else ever read `boostedUntil` — added a `@Scheduled` job (`BoostExpiryScheduler`, configurable interval) to clear expired boosts. Verified the scheduler actually fires by running it at a 5-second interval and confirming a backdated boost flipped back to `false`.

### 9. In-App Messaging ("Contact the Dealer")
Asked to clarify scope first — phone reveal, a one-way lead form, or full two-way messaging — user chose **full in-app messaging**. Modeled as a `Conversation` (one per listing+buyer pair, reused across multiple messages) containing `Message`s. `POST /api/listings/{id}/conversations` starts/continues a thread (`409` if a dealer messages their own listing); `GET /api/conversations` lists threads with unread counts and last-message preview; `GET/POST /api/conversations/{id}/messages` reads (marking read) and replies, participant-only (`403` for outsiders). REST/polling only, no WebSockets — matches the rest of the API's architecture. Explicitly re-verified (rather than assumed, after the delete-cascade lesson) that deleting a listing with an active conversation cascades cleanly with zero orphaned rows.

### 10. Flutter Frontend Readiness
Asked whether the backend is ready for Flutter frontend work. Assessment: yes on features (20 endpoints covering the full MVP flow — auth, browse/search, photos, save, message, post), but flagged practical gaps — no OpenAPI spec, no CORS config (irrelevant for mobile, blocking for Flutter Web), everything currently on `localhost` (fine for emulator/simulator, not reachable from a physical phone without LAN/tunnel setup), no deployment anywhere yet, and no automated test suite in the codebase itself (all verification so far has been via the external Postman/newman collection). User confirmed they'll test on emulator/simulator to start, which needs no extra backend config beyond the standard `10.0.2.2` (Android emulator) / `localhost` (iOS Simulator) base-URL convention. Scaffolding the Flutter project itself had not started as of this summary.

---

## Bugs Found and Fixed (technical reference)

| # | Bug | Root Cause | Fix |
|---|---|---|---|
| 1 | Flyway migrations never ran | Spring Boot 4 modularized autoconfiguration out of the core jar; raw `flyway-core` no longer auto-configures | Switched to `spring-boot-starter-flyway` |
| 2 | Real error codes (400/401/404/409/402) all returned as `403` | `/error` wasn't `permitAll`; internal error-dispatch forwards get denied as a new anonymous request | Permitted `/error`; added an explicit `401` `AuthenticationEntryPoint` |
| 3 | Fix "didn't work" on retest | Server process was never restarted — still running pre-fix bytecode | Diagnosed via git diff + process start-time; killed and restarted |
| 4 | `500` listing saved listings | Lazy `Listing` proxy accessed after the repository's own transaction/session closed | `JOIN FETCH` query instead of relying on transaction timing |
| 5 | `500` deleting a listing with images | Hibernate's in-session consistency check doesn't know about DB-level `ON DELETE CASCADE`; still-loaded `ListingImage` entities referenced the disappearing parent | Explicitly delete image rows via JPA before deleting the listing |
| 6 | Orphaned S3 objects possible on failed delete | S3 deletion happened before the DB transaction was guaranteed to commit | Deferred S3 cleanup to `afterCommit` via `TransactionSynchronizationManager` |
| 7 | Boost would stay active forever (caught before shipping) | `boostedUntil` was stored but nothing ever read it to expire the flag | Added a scheduled job to clear expired boosts |
| 8 | Recurring Postman assertion failures | `String(numericId)` compared against `pm.collectionVariables.get()`, which returns the original JS number type within a run, not a string | Compare numbers directly, no `String()` wrapper |

---

## Current API Surface (20 endpoints)

**Dealers / Auth**
- `POST /api/dealers` — register (returns dealer + token; `409` duplicate email)
- `GET /api/dealers/{id}` — public
- `POST /api/auth/login`

**Listings**
- `GET /api/listings` — public search (make, model, city, price range, year range, paginated)
- `GET /api/listings/{id}` — public
- `POST /api/listings` — create (`402` past tier quota)
- `PUT /api/listings/{id}` — edit, owner-only, ACTIVE-only (`409` otherwise)
- `POST /api/listings/{id}/mark-sold` — owner-only
- `POST /api/listings/{id}/boost` — owner-only, ACTIVE-only, 7-day expiry
- `DELETE /api/listings/{id}` — owner-only, any status

**Listing Images**
- `GET /api/listings/{id}/images` — public gallery
- `POST /api/listings/{id}/images` — owner-only, multipart, JPEG/PNG/WebP, 5MB/10-image caps
- `DELETE /api/listings/{id}/images/{imageId}` — owner-only

**Saved Listings**
- `POST /api/saved-listings/{listingId}` — save (idempotent)
- `DELETE /api/saved-listings/{listingId}` — unsave
- `GET /api/saved-listings` — paginated, mine

**Messaging**
- `POST /api/listings/{id}/conversations` — start/continue a thread
- `GET /api/conversations` — mine, with unread counts
- `GET /api/conversations/{id}/messages` — read + mark read, participant-only
- `POST /api/conversations/{id}/messages` — reply, participant-only

All mutating endpoints require a JWT bearer token except registration and login. `GET /api/listings/**` and `GET /api/dealers/**` are public.

---

## Commit History

| Commit | Message |
|---|---|
| `c909e9d` | feat: scaffold Spring Boot car marketplace with listings and dealer tiers |
| `5c3ceb4` | feat: replace placeholder Basic auth with per-dealer JWT auth |
| `3a6bacb` | test: add Postman walkthrough collection for dealer/listing API |
| `825419b` | fix: correct Flyway autoconfiguration and unmask real HTTP status codes |
| `774a105` | feat: let dealers save/favorite listings as buyers |
| `d837c8e` | feat: add listing image upload via S3-compatible storage |
| `abedf2a` | feat: allow dealers to edit their published listings |
| `46ec99e` | feat: add listing deletion and boost activation |
| `6b6b2b1` | feat: add in-app buyer/dealer messaging |

Working tree has stayed clean after every commit except one intentionally untracked file: `CONVERSATION.md` (this file), which was never added to git.

---

## Known Gaps / Not Yet Built

- **Payments**: subscription tiers and the `402` quota gate exist, but nothing actually processes a payment to upgrade a dealer's tier. Given Syria's sanctions situation, likely needs cash-on-meetup confirmation, a local gateway, or crypto rather than Stripe.
- **Verification**: no email/phone verification at registration.
- **Trust signals**: no dealer ratings/reviews, no admin/moderation tooling.
- **Search/UX polish**: no full-text description search, no client-chosen sort (fixed boosted+newest order only), limited filter set (no transmission/fuel type/condition), no dealer public-profile page listing their inventory.
- **Ops/deployment**: no Dockerfile for the app itself (only Postgres/MinIO are containerized), no OpenAPI spec, no CORS config, no environment-specific profiles, `jwt.secret` is still a placeholder value, no automated test suite in the codebase (all verification has been via the external Postman/newman collection).

## Postman Collection

`postman/souq-sayarat-api.postman_collection.json` — 68 requests, 80 assertions, all passing as of the last run. Covers registration/login, ownership checks, the FREE-tier quota gate, saved listings, editing (including the sold-listing lock), boosting (including the sold-listing lock and reuse-safe idempotency), deletion (including cascade cleanup), and messaging (conversation reuse, unread counts, read receipts, participant-only access). Image upload is intentionally not automated in the collection since multipart file upload isn't portable across machines — covered by manual curl verification instead.

## Where This Left Off

Discussing readiness to start a Flutter frontend. Backend feature set was judged sufficient to start; user confirmed they'll test against an emulator/simulator initially (no extra backend config needed for that path — `10.0.2.2` for Android emulator, `localhost` for iOS Simulator). Flutter project scaffolding had not yet started.
