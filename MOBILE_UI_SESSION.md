# Session Summary: Flutter Mobile App — Build, UI/UX, Filters, Recommendations

Continuation of the Souq Sayarat project (see `CONVERSATION.md` for backend/product history). This session took the Flutter project from "scaffolded but never run" to a fully working, professionally styled mobile app exercised end-to-end on an Android emulator, plus two new backend features (vehicle filters, a personalized recommendation feed) and a redesigned listing detail page.

---

## 1. Getting the Flutter App Running

Started from "how to run the flutter simulation" — the `mobile/` Flutter project existed on disk but had never actually been launched.

**Environment setup performed:**
- Verified Flutter 3.24.4 SDK already installed; ran `flutter doctor`, accepted Android SDK licenses (`flutter doctor --android-licenses`)
- Launched the Android emulator (`Medium_Phone_API_35`, Android 15)
- First build hit **AGP 8.1.0 + JDK 21 + compileSdk 35 incompatibility** (a known `jlink`/`JdkImageTransform` bug) — fixed by bumping to AGP 8.3.2, pinning `compileSdk = 35` explicitly, bumping Gradle wrapper to 8.6, and setting `ndkVersion = "25.1.8937393"` to match plugin requirements
- First successful build took ~14 minutes (cold Gradle/AGP download); every rebuild since then took 10–40 seconds

**A resource-exhaustion incident:** mid-session the emulator threw a "Process system isn't responding" ANR, traced to host RAM pressure from multiple accumulated Gradle daemons across repeated builds. Fixed by running `gradlew --stop` to free ~2.7GB, after which the emulator recovered normally.

---

## 2. Professional UI/UX Rebuild

The original scaffold was a single `main.dart` with a counter-app template and one hand-rolled listings screen. Rebuilt as a full app matching a professional car-marketplace layout (referenced against AutoScout24's structure), scoped to what fits this marketplace (no financing/insurance partnerships, no trade-in valuator — flagged as out of scope given the project's Syria-market constraints already noted in earlier sessions).

**Navigation**: 5-tab bottom nav — Home · Search · Sell · Saved · Account — with messaging reached via a badged inbox icon in the Home app bar rather than a 6th tab.

**Theme**: Material 3, navy (`#14213D`) primary + amber (`#FCA311`) accent (matches the existing "boosted" lightning-bolt color), light and dark mode both supported via `AppTheme.light` / `AppTheme.dark`.

**Screens built:**
- **Home** — search bar, boosted carousel ("Featured"), main feed
- **Search** — Make/Model/City text filters, Price/Year/Mileage range sliders, Condition/Fuel type/Transmission/Body type chip filters
- **Listing Detail** — image gallery, save (heart), contact-dealer flow (redesigned again in section 5 below)
- **Login / Register** — email+password auth against the existing JWT backend
- **Saved** — saved-listings list, login-gated
- **Sell** → **Add/Edit Listing** — 2-step flow (Details → Photos), login-gated
- **Account** — profile card, subscription tier chip, active-listing quota bar, links to My Listings / Inbox, logout
- **My Listings** — dealer's own listings with status-aware actions (Edit/Mark sold/Boost hidden once SOLD; Boost disabled once already boosted)
- **Inbox / Conversation** — message threads, polling-based (matches the backend's REST-only messaging design)

**New architecture**: `lib/` reorganized into `api/`, `models/`, `screens/<feature>/`, `widgets/` — replacing the original flat single-file scaffold.

**New Flutter dependencies added**: `flutter_secure_storage` (JWT persistence), `image_picker` (photo uploads), `http_parser` (explicit multipart content-type), `url_launcher` (tap-to-call).

---

## 3. Real Bugs Found and Fixed

All of these were caught by actually driving the app on the emulator (via `adb`/`uiautomator`), not just by reading code — several were silent failures that produced no visible error.

| # | Bug | Root Cause | Fix |
|---|---|---|---|
| 1 | Registering, then navigating back, left the UI showing "logged out" even though the token saved correctly | `RegisterScreen` used `Navigator.popUntil((r) => r.isFirst)` on success, which yanks straight to the app root and bypasses the `push<bool>` future that `AccountTab`/`SellTab`/`SavedTab` were awaiting to know login succeeded | Changed to `Navigator.pop(true)` at each level, with `LoginScreen`'s "Register" link propagating the result up (`pop(true)` on success) so the chain resolves correctly regardless of which tab initiated login |
| 2 | Image upload always failed with `400` from the app (but worked fine via `curl`) | Dart's `http.MultipartFile.fromPath` guesses `Content-Type` from the file's path extension; `image_picker`'s cached file doesn't reliably carry one, so it fell back to `application/octet-stream` — which the backend's strict content-type whitelist (`image/jpeg`/`png`/`webp`) rejected | `ApiClient.uploadFile` now sets `contentType: MediaType.parse('image/jpeg')` explicitly (safe default since `image_picker`'s `imageQuality` option always re-encodes to JPEG) |
| 3 | Listing images/photos threw `SocketException: Connection refused` and a `RenderFlex` overflow (ugly yellow/black stripe) inside `ListingCard` | Backend returns absolute media URLs pointing at `localhost:9000`, which resolves to the emulator itself, not the host machine — same class of issue as the API base URL, which was already correctly aliased to `10.0.2.2`. Also `Image.network` had no `errorBuilder`, so Flutter's default error text rendered unconstrained | Added `resolveMediaUrl()` in `api_client.dart` to rewrite `localhost`/`127.0.0.1` → `10.0.2.2` on every image URL at parse time; added `errorBuilder` fallbacks to every `Image.network` call across the app |
| 4 | **Systemic bug, 7 occurrences**: pull-to-refresh and post-action refreshes (Home, Saved, Account, My Listings, Sell, Inbox, Conversation) silently stopped updating the UI, even though the underlying data had changed on the backend | `setState(() => _future = _load())` — the arrow function's body is the assignment *expression*, which evaluates to the assigned `Future`. `setState` detects a non-void return value and throws an assertion in debug mode — critically, **before** calling `markNeedsBuild()`, so the widget never actually rebuilds even though the field was reassigned | Rewrote every occurrence as `setState(() { _future = _load(); })` (block body, implicit void return) across `home_tab.dart`, `saved_tab.dart`, `account_tab.dart`, `my_listings_screen.dart`, `sell_tab.dart`, `inbox_screen.dart`, `conversation_screen.dart` |
| 5 | Tap-to-call did nothing, no error shown | `AndroidManifest.xml`'s `<queries>` block declared `android.intent.action.DIAL` for the `tel:` scheme, but `url_launcher` actually fires `ACTION_VIEW` — Android's package-visibility rules silently blocked resolution since the declared query didn't match the runtime intent | Added a matching `<queries><intent><action android:name="android.intent.action.VIEW"/><data android:scheme="tel"/></intent></queries>` entry; verified the Google Dialer app now opens correctly, pre-filled with the seller's number |

---

## 4. Vehicle Filters (Condition / Fuel Type / Transmission / Body Type / Mileage)

Prompted by a reference screenshot of AutoScout24's filter screen. Scoped down to what fits this marketplace — explicitly **skipped** SuperDEAL sponsorship, financing calculator, insurance comparison, warranty/history reports, EU emissions class, seller-type (B2B/private), color/upholstery, seats/doors, and power/horsepower, since none of these apply to a Syrian car marketplace MVP.

**Backend**: migration `V6__listing_filter_fields.sql` adds `condition`, `fuel_type`, `transmission`, `body_type` columns to `listings`; four new enums (`Condition`, `FuelType`, `Transmission`, `BodyType`); wired through `Listing` entity, `ListingRequest`/`ListingResponse`, `ListingSearchCriteria`, `ListingSpecifications`, and new `@RequestParam`s on `GET /api/listings`. Also added a **Mileage range filter** — the `mileageKm` data already existed but was never filterable.

**Frontend**: dropdowns added to the Add/Edit Listing form (so listings can actually carry these values), chip-based filters + a mileage `RangeSlider` added to the Search screen, and the new attributes now render as chips on Listing Detail.

**Verified**: created a listing with all four fields set via `curl`, confirmed the backend's filter query matched it, then confirmed the same filter combination in the app UI correctly returned exactly that listing ("1 result").

---

## 5. Personalized Recommendation Feed

User request: make the Home feed suggest listings based on the user's previous searches and listings from the same city/price range as the user.

**Design** (a deliberately simple, explainable heuristic — not ML, appropriate for this marketplace's scale):
1. Every authenticated search already carries the user's JWT (the Flutter `ApiClient` always attaches the Bearer token when present), so the backend transparently logs city + price-range filters to a new `search_history` table whenever a logged-in dealer searches with at least one meaningful filter — no extra frontend code needed for tracking.
2. `GET /api/listings/recommended` (new, auth-required) ranks all active listings by: **boosted first** (existing business rule) → **city match** (dealer's own registration city, or any city from their last 20 searches) → **price match** (within their searched min/max range) → **recency**.
3. New/first-time users still get city-personalized results immediately, since their registration city always counts as a signal even with zero search history.

**Backend**: migration `V7__search_history.sql`, `SearchHistory` entity/repository, `ListingSpecifications.recommended(...)` (uses JPA Criteria `selectCase()` for the ranking `ORDER BY`, not a filtering predicate — so the whole catalog stays browsable, just re-ranked), `ListingService.recordSearch()` / `.recommended()`, new endpoint wired into `SecurityConfig`.

**Frontend**: `HomeTab` now calls `/api/listings/recommended` when logged in (section header becomes "Recommended for you") and falls back to the public `/api/listings` feed when logged out.

**Verified live**: with the test dealer registered in Damascus, every Damascus listing clustered immediately after the boosted ones in the Home feed, ahead of listings from other cities — confirmed via screenshot on the emulator.

---

## 6. Listing Detail Screen Redesign

Prompted by a reference screenshot of an AutoScout24 listing page. Rebuilt to match the visual pattern (sectioned cards with icon headers, quick-spec grid, seller card) using **only data this marketplace actually has** — no financing/insurance/trade-in/popularity-stats sections, which don't apply here.

**New structure**: image gallery with a page-counter overlay ("1/N") → title + boosted badge → large bold price → location + status chip → divider → quick-spec grid (mileage, year, fuel type, transmission, body type, condition, as icon rows) → "Vehicle description" section → "Seller" card (dealer name, city, member-since year, tap-to-call button) → horizontal "Similar vehicles" row (same make, excludes current listing, tap to navigate). The existing sticky bottom action bar (Save heart + Contact dealer) is unchanged.

Required adding `createdAt` to the Flutter `Dealer` model and a `GET /api/dealers/{id}` fetch inside the listing-detail load, plus the `url_launcher` package and its manifest fix (bug #5 above) for the Call button.

---

## Current State

- Backend: migrations through `V7__search_history.sql`; new endpoints `GET /api/listings/recommended`, `GET /api/listings/mine` (added earlier this session for My Listings), plus the filter query params on `GET /api/listings`
- Mobile: full 5-tab app, `flutter analyze` clean throughout, every major flow (register → browse → search/filter → save → sell with photos → manage listings → message a dealer → view recommended feed) verified end-to-end on the Android emulator via `adb`/`uiautomator`, not just eyeballed
- Both backend and Flutter app were running live against each other (Postgres + MinIO in Docker, Spring Boot on `:8080`, emulator via `10.0.2.2`) for the entirety of this session's verification work

## Left Off / Not Yet Addressed

The user asked to "implement an object database for the images." Before starting, I checked and found this **already exists** — MinIO (S3-compatible object storage) has backed image uploads since an earlier session; binaries go to MinIO via the AWS S3 SDK, only the storage key + metadata live in Postgres. I asked a clarifying question (local on-device image caching vs. richer image metadata vs. something else) since the request as phrased could mean several different things and the existing object storage seemed to already satisfy the literal ask — this was interrupted before the user answered. **Next step: re-ask or clarify scope before building anything here.**
