# Mobile UI/UX roadmap

This roadmap turns the UX gap analysis (2026-07-17) into an ordered implementation plan for the
Flutter app. Features are built **one at a time**, each on its own branch. The app already has a
strong foundation — a token-based design system (`mobile/lib/theme.dart`: `AppColors`,
`AppSpacing`, `AppRadii`, `AppShadows`), light/dark themes with a toggle, the `LiquidGlass`
surface language, IBM Plex Sans Arabic, and full RTL layout — so this plan is about *perceived
performance, motion, and detail polish*, not a redesign.

## Conventions that apply to every feature

Stated once here instead of repeated per feature:

1. **Tokens only** — colors, spacing, radii, and shadows come from `AppColors` / `AppSpacing` /
   `AppRadii` / `AppShadows`. No new hard-coded `Color(0x...)` or magic paddings in screens;
   if a value is missing, add a named token first.
2. **Both themes, always** — every new widget is checked in light *and* dark mode before the
   branch is done. Anything brightness-dependent branches on `Theme.of(context).brightness`,
   never on the toggle state directly.
3. **RTL-aware** — use `EdgeInsetsDirectional`, `PositionedDirectional`, `AlignmentDirectional`,
   and `start/end` throughout (the codebase already does this — keep it). Animations that sweep
   horizontally (shimmer!) must read right-to-left.
4. **Dependency-light** — prefer a small hand-rolled widget over a package. A package is
   justified only when it buys real infrastructure (disk caching); each addition is called out
   explicitly in the feature.
5. **One shared widget, not N copies** — reusable pieces land in `mobile/lib/widgets/` and every
   screen consumes the same widget. No per-screen skeleton or empty-state forks.
6. **Motion discipline** — durations 150–300 ms, standard easing (`Curves.easeOutCubic` family),
   and every decorative animation is skipped when `MediaQuery.disableAnimations` is true.
7. **Tests** — widget tests in `mobile/test/` mirroring `lib/` (the pattern set by
   `theme_controller_test.dart`, `widgets/theme_toggle_test.dart`): render both themes, assert
   the states (loading → data → error → empty) a screen can show.
8. **Definition of done** — `flutter analyze` clean, `flutter test` green, and the change
   verified live on the emulator (scroll performance eyeballed on the home feed, not just
   widget-tested).

---

## Phase 1 — Perceived performance

The app is fast; it just doesn't *look* fast. Every list screen currently shows a centered
`CircularProgressIndicator` and every image pops in raw. This phase is the highest-impact work
in the whole plan, especially on slow Syrian connections.

### 1. Skeleton foundation (shimmer primitives)

Everything later in the phase builds on this, so it ships first and alone.

- **Widget** `mobile/lib/widgets/skeleton.dart`, hand-rolled (no package):
  - `Shimmer` — an `AnimationController`-driven gradient sweep painted over children via
    `ShaderMask`; one controller per subtree (wrap the whole skeleton screen, not each box)
    so 12 placeholder cards don't run 12 tickers. Sweep direction follows `Directionality`
    (right-to-left in Arabic).
  - `SkeletonBox` / `SkeletonLine` — rounded rects using `AppRadii` tokens; base color derived
    from theme (`surfaceElevated`-ish in dark, `linen`-ish in light), highlight a few percent
    lighter. Respect `MediaQuery.disableAnimations` (render static boxes, no sweep).
- **Composites** in the same file, mirroring real layouts *exactly* (same aspect ratios,
  paddings, and text-line heights, so the data swap doesn't jump):
  - `SkeletonGridCard` — mirrors `ListingGridCard`: 4:3 image block + title line + price line +
    metadata line.
  - `SkeletonListTile` — mirrors the row cards (inbox, saved, my-listings): 94×94 leading block
    + two lines.
  - `SkeletonDetail` — mirrors the detail screen: 260-high gallery block + title/price lines +
    quick-specs card.
- **Tests**: golden-free widget tests — skeletons build in both themes, static when animations
  are disabled, and one shimmer controller drives the tree.
- **Size**: M.

### 2. Skeletonize every loading state

Replace the bare spinner in each `ConnectionState.waiting` branch with the matching skeleton:

- Home feed `home_tab.dart` → sliver layout of `SkeletonGridCard`s (mimic the real slivers:
  search stub stays interactive, boosted strip + grid placeholders below).
- Search results `search_screen.dart` → grid of `SkeletonGridCard`s under the (real) filter bar
  so filters stay usable while results load.
- Listing detail `listing_detail_screen.dart` → `SkeletonDetail`.
- Saved `saved_tab.dart`, My listings `my_listings_screen.dart`, Inbox `inbox_screen.dart`,
  Conversation `conversation_screen.dart` → `SkeletonListTile` lists (conversation: bubble-shaped
  lines).
- Keep spinners only where they mean "working", not "loading": inline button progress
  (login/register/save buttons) stays as-is.
- **Pagination affordance**: the bottom-of-list loaders keep their small spinner but gain a
  skeleton row, so the next page appears to "materialize".
- **Tests**: per-screen widget test asserting skeleton on pending future, real cards on data.
- **Size**: M.

### 3. Cached and progressive images

The single biggest real-performance item for the market: `Image.network` currently re-downloads
every photo per session and decodes sellers' multi-MB photos at full resolution.

- **Dependency** (justified per convention 4): `cached_network_image` — disk cache means the
  feed is instant on revisit and saves users' mobile data.
- **Widget** `mobile/lib/widgets/listing_image.dart` wrapping `CachedNetworkImage` so screens
  never touch the package directly (one place to swap later):
  - placeholder = static `SkeletonBox`, 200 ms fade-in on load, existing `_CarPlaceholder`
    look on error.
  - `memCacheWidth` scaled to slot size (~600 px grid cards, ~250 px row thumbnails,
    ~1200 px gallery) — kills decode jank and memory spikes.
- **Adopt** in `listing_card.dart` (both cards), detail gallery, inbox avatars/thumbs, saved +
  my-listings rows.
- **Tests**: widget test for placeholder → error fallback; manual emulator pass for cache-hit
  behavior (airplane mode after first load).
- **Size**: M.

### 4. Hero transition + gallery upgrade

- **Hero** from the card image (`ListingGridCard` / `ListingCard`) to the detail gallery's
  first image — tag by listing id. Card and detail must share the `listing_image.dart` widget
  so the flight looks seamless.
- **Gallery** (`listing_detail_screen.dart:343` `_buildGallery`): keep the `n/m` counter, add
  animated page-indicator dots for ≤8 images, and tap-to-fullscreen: a black immersive route
  with `InteractiveViewer` pinch-zoom, swipe-down to dismiss, sharing the same `PageController`
  index in and out.
- **Size**: M.

---

## Phase 2 — Color, shape, and surface polish

The palette (obsidian / titanium / champagne / linen) is distinctive; this phase makes it
*systematic* rather than changing it.

### 5. Semantic color tokens + opacity audit

- `AppColors` has `danger` but no `success` / `warning` / `info` — SnackBars and status chips
  currently improvise (e.g. `Colors.red.shade300` in `home_tab.dart`). Add semantic tokens
  (success: derive from `olive`; warning: from `bronze`; info: `iceBlue`) with on-colors that
  pass contrast in both themes.
- Sweep the ~40 ad-hoc `onSurface.withOpacity(0.38/0.54/0.66/0.82)` call sites into named
  emphasis tokens (`AppColors.emphasisHigh/Medium/Low` or a `ThemeExtension`), so text emphasis
  is consistent app-wide.
- Standardize status chip styling (listing status, boost badge, subscription tier) into one
  `StatusChip` widget using the semantic tokens.
- **Tests**: contrast unit test (relative-luminance check ≥ 4.5:1 for text tokens on their
  surfaces in both themes).
- **Size**: M.

### 6. Empty-state system

Every list screen has a data-empty case; they should share one voice.

- **Widget** `mobile/lib/widgets/empty_state.dart`: `EmptyState(icon, title, subtitle, ctaLabel,
  onCta)` in a `LiquidGlass` card, consistent with the (already good) home-tab error card.
- Adopt with tailored copy + CTA: home (no listings → "كن أول من يعرض سيارته"), search (no
  results → "امسح الفلاتر" action that actually clears them), saved (→ CTA to browse), my
  listings (→ CTA to sell tab), inbox (→ explanatory copy).
- Error states unify on the same widget (icon/copy swap + "إعادة المحاولة"), replacing the
  screens that still show raw error text without a retry button.
- **Tests**: widget test per adopted screen for the empty branch.
- **Size**: S.

### 7. Surface and shape consistency pass

- One elevation story: feed cards use `AppShadows.feedCard`, other cards use borders; decide
  the rule (shadow = tappable content card, border = static container) and apply it.
- Radii audit: everything maps to `AppRadii.card/image/control`; the strays (`6`, `7`, `12`
  literals in badges and counters) become tokens (`AppRadii.badge`).
- `LiquidGlass` parameter drift (each screen passes its own tint/opacity/blur): capture the 2–3
  recurring recipes as named constructors (`LiquidGlass.panel`, `LiquidGlass.chip`) so glass
  looks identical everywhere.
- **Size**: S.

---

## Phase 3 — Motion and micro-interactions

### 8. Haptics + touch feedback

- `HapticFeedback.lightImpact()` on: save-heart toggle, boost confirm, listing submit, message
  send, pull-to-refresh trigger. `selectionClick()` on filter chip toggles. One tiny helper
  (`AppHaptics`) so call sites stay one-liners and it can be globally disabled.
- Audit tap targets while there: every `InkWell`/`IconButton` ≥ 48 dp, ripples clipped to the
  card radius (the cards already do this via `Material` + `clipBehavior` — extend to the strays).
- **Size**: S.

### 9. State-change animations

- Save-heart: `AnimatedScale` bounce (1 → 1.25 → 1) + color cross-fade on toggle.
- Async swaps: wrap loading → data → error → empty branches in `AnimatedSwitcher` (200 ms fade)
  so skeletons dissolve into content instead of snapping (builds directly on features 1–2).
- First-page entrance: staggered fade+rise (30 ms/card, capped at ~8 cards) on the home grid's
  initial load only — never on pagination or refresh.
- Unread badge in the inbox app-bar icon: animated count change (`AnimatedSwitcher` scale).
- **Size**: M.

### 10. Navigation transitions

- `pageTransitionsTheme` in `AppTheme._build`: fade-through for tab-level and standard pushes
  (`FadeForwardsPageTransitionsBuilder` / `ZoomPageTransitionsBuilder`) instead of the platform
  default slide; the listing-detail push keeps its Hero (feature 4) and gains a fade-through
  backdrop.
- Bottom-nav tab switches in `home_shell.dart`: 150 ms fade between tabs (keep state with an
  `IndexedStack` + opacity, don't rebuild tabs).
- **Size**: S.

---

## Phase 4 — Content detail polish

### 11. Numbers, dates, and Arabic copy

- Price: thousands separators (`$25,000` — mileage already does this in `listing_card.dart`,
  price doesn't); one shared `formatPrice`/`formatNumber` util in `mobile/lib/l10n/` used by
  cards, detail, and the sell form preview.
- Relative timestamps on listings and messages ("منذ ٣ أيام") with correct Arabic plural forms
  (دقيقة/دقيقتان/دقائق) — hand-rolled table, no intl dependency needed for one locale.
- Sweep for `titleCase(...)` leaks of raw enum values on the detail screen: map fuel type,
  transmission, body type, condition through the existing Arabic label tables in
  `l10n/arabic_labels.dart` everywhere they surface.
- **Tests**: pure unit tests for formatters incl. plural boundaries (1, 2, 3–10, 11+).
- **Size**: S.

### 12. Search & filter UX

- Active-filter count badge on the filter button; horizontal row of active-filter chips above
  results, each individually clearable, plus "مسح الكل".
- Recent searches (local, `flutter_secure_storage` not needed — plain shared prefs scope) shown
  under the search field before typing; tap to re-run.
- Result count header ("١٢٤ نتيجة") + sort control surfaced as a chip instead of hiding in a
  menu (if sort exists server-side; otherwise skip sort).
- **Size**: M.

### 13. Sell-flow form polish

- The add/edit listing screen is the longest form in the app: group it into titled
  `LiquidGlass` sections (already partially done), add inline validation on blur (not only on
  submit), and a sticky bottom submit bar showing completeness ("٣ حقول متبقية").
- Image picker grid: upload progress per tile (determinate when the API reports progress),
  drag-handle affordance for the reorder feature (backend #12 shipped), cover-photo badge on
  the first image.
- Post-submit success screen with a "عرض الإعلان" CTA instead of a bare pop.
- **Size**: L.

### 14. Accessibility + RTL audit (continuous; finalize before store submission)

- `Semantics` labels on icon-only buttons (save heart, theme toggle, filter, gallery), grouped
  card semantics ("تويوتا كورولا ٢٠٢٠، ١٥٬٠٠٠ دولار، دمشق").
- Text scaling: screens survive 1.3× font scale without overflow (fix `Spacer()`-squeezed card
  text with `FittedBox`/min lines where needed).
- Contrast spot-check follows from feature 5's tokens; verify `champagne` on dark surfaces for
  small text (borderline — may need a lighter variant for text vs. borders).
- TalkBack pass on the emulator for the buy flow (feed → detail → contact seller).
- **Size**: M.

---

## Suggested order and rationale

| # | Feature | Why this position |
|---|---------|-------------------|
| 1 | Skeleton foundation | Prerequisite for 2, 3, 9 |
| 2 | Skeletonize screens | Biggest visible win, ships right on top of 1 |
| 3 | Cached images | Biggest *real* win on slow connections; placeholder needs 1 |
| 4 | Hero + gallery | Completes the "feels premium" loading story |
| 5 | Semantic tokens | Foundation for 6, 9, 14 |
| 6 | Empty states | Cheap, high polish-per-line |
| 7 | Surface consistency | Cheap; locks the design system before motion work |
| 8 | Haptics | Small, independent |
| 9 | State animations | Needs 1–2 (skeleton dissolve) and 5 (colors) |
| 10 | Nav transitions | Small; after 4 so Hero and transitions are designed together |
| 11 | Numbers/dates | Small, independent, high perceived quality |
| 12 | Search UX | Larger; benefits from 6 (empty results) |
| 13 | Sell-flow polish | Largest; benefits from all foundations |
| 14 | A11y/RTL audit | Continuous; final gate before store submission |

Each feature ships as its own branch and PR with the conventions checklist satisfied. Phases 1
and 2 together transform perceived quality the most; if time is short, ship 1–6 and defer the
rest.
