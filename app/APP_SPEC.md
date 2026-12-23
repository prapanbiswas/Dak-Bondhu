# Dak Bondhu (ডাক বন্ধু) — Complete App & UI Blueprint

This single document describes everything needed to understand, recreate, or extend the **Dak Bondhu (ডাক বন্ধু)** Android app from scratch using Kotlin, Jetpack Compose, and Material 3.

---

## 1. App Overview & Core Purpose

- **App name:** `Dak Bondhu` (English) / `ডাক বন্ধু` (Bengali — default primary language)
- **Package / App ID:** `namespace = "com.example"`, `applicationId = "com.aistudio.dakbondhu.bdpost"`
- **Platform:** Android (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 37`), Kotlin + Jetpack Compose + Material 3
- **Theme:** Warm, light-only **vintage postcard / heritage Bangladesh Post** aesthetic featuring aged cotton paper backgrounds, red & indigo airmail chevron stripes, scalloped perforated postage stamps, tilted circular postmark cancellation seals (`ঢাকা জিপিও` / `DHAKA GPO`), dashed airmail flight arcs, wax-seal status pills, and an animated postman-bird mascot (**Dakbhai**).
- **Privacy:** 100% local-first. No user accounts, no analytics, no remote backend operated by the app, no storage permissions required. All tracking IDs, nicknames, and timelines stay on-device in Room + DataStore.
- **No debug UI:** Debug/raw HTML response viewers are intentionally omitted from the app.

### Supported Mail Types (Unified Tracker)
1. **International Incoming Mail** (`MailType.INTERNATIONAL`)
   - Fetches tracking updates automatically in the background from Bangladesh Post's official IPS endpoint:
     `https://ipsbd.bdpost.gov.bd/app_mail_tracking/search1.php`
   - Parses JSON-encoded HTML (`table#tbl_result`), sanitizes/validates every row, deduplicates strictly in Room, maps statuses to 5-step milestones + friendly stages, renders a postal ledger timeline, and fires local notifications when genuinely new events arrive.
2. **Domestic Bangladesh Post Mail** (`MailType.DOMESTIC`)
   - Stores 13-character domestic tracking IDs (e.g., `DP743148498BD`) neatly on-device.
   - Skipped by background international polling.
   - Opens inside an embedded, TLS-strict `WebView` displaying the official Bangladesh Post DMS portals:
     - Primary portal: `https://bpodms.gov.bd/`
     - Alternate/report portal: `https://report.dms.bdpost.gov.bd/`
   - Attempts safe JavaScript prefill of the tracking ID (alphanumeric only) into the portal's visible search/tracking input on page load.
   - Lets the user toggle Delivered / In Transit status manually and share a vintage domestic postcard image.

---

## 2. Project Configuration & Dependencies

- **Gradle / AGP / Kotlin:** Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.4.21`
- **Build features:** Release enables R8 minification (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`) with ProGuard keep rules for Room, WorkManager, OkHttp, Jsoup, DataStore, and Coroutines.
- **Versioning:** `versionName = "1.0"`; `versionCode` reads from `VERSION_CODE` environment variable (defaults to `1`).
- **CI/CD (GitHub Actions):**
  - `.github/workflows/build-check.yml`: runs tests + lint on pull requests.
  - `.github/workflows/release.yml`: runs tests + lint, builds signed release APK (falls back to debug signing when `KEYSTORE_BASE64` secret is absent), generates `SHA256SUMS.txt`, tags `v<versionName>-build<run_number>`, uploads artifact + GitHub Release.
  - **Note for CI:** Robolectric tests pin `sdk = 35` (`app/src/test/resources/robolectric.properties` and `@Config(sdk = [35])`) so they run cleanly on JDK 17.
- **Core Libraries:**
  - Jetpack Compose + Material 3 + Navigation Compose
  - Room (SQLite ORM with KSP + explicit non-destructive migrations v1 → v5)
  - Jetpack DataStore Preferences (plus a small `SharedPreferences` mirror exclusively for synchronous locale reading in `attachBaseContext`)
  - OkHttp (networking with 15s timeout & mobile browser headers)
  - Jsoup (strict HTML parsing of `table#tbl_result`)
  - WorkManager + `ForegroundService` (`dataSync`) + `BootReceiver`
  - AndroidX Core `FileProvider` (zero-permission PNG postcard image sharing)
  - JUnit + Robolectric + Compose UI Test

### Android Manifest Permissions & Components
- `INTERNET`
- `POST_NOTIFICATIONS` (requested gracefully at runtime on Android 13+)
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_DATA_SYNC`
- `RECEIVE_BOOT_COMPLETED`
- Registered components:
  - `.MainActivity` (`exported="true"`, `launchMode="singleTop"`)
  - `.service.ParcelWatchService` (`exported="false"`, `foregroundServiceType="dataSync"`)
  - `.service.BootReceiver` (`exported="true"`, listens to `BOOT_COMPLETED` & `MY_PACKAGE_REPLACED`)
  - `androidx.core.content.FileProvider` (`authorities="${applicationId}.fileprovider"`, `exported="false"`, `grantUriPermissions="true"`, resource `@xml/file_paths` mapping `<cache-path name="shared_postcards" path="shared_postcards/" />`)

---

## 3. Architecture & File Structure

Clean **MVVM + Repository** architecture with constructor injection via `AppContainer` on `DakBondhuApp`:

```
app/src/main/java/com/example/
├── DakBondhuApp.kt                  # Initializes AppContainer, NotificationChannels, WorkManager
├── MainActivity.kt                  # Edge-to-edge host, attachBaseContext locale, NavHost, Splash, Battery dialog, Add sheet
├── data/
│   ├── api/BdPostApiClient.kt       # OkHttp client targeting ipsbd.bdpost.gov.bd
│   ├── db/
│   │   ├── DakBondhuDatabase.kt     # Room v5 database + MIGRATION_1_2..4_5
│   │   ├── ParcelDao.kt             # Reactive Flows + atomic CRUD + OnConflictStrategy.IGNORE inserts
│   │   └── ParcelEntity.kt          # TrackedParcelEntity, ParcelEventEntity, ParcelWithEvents, FetchState, MailType
│   ├── parser/
│   │   ├── BdPostHtmlParser.kt      # Single strict parser: JSON decode -> table#tbl_result -> sanitizer -> events
│   │   └── StatusMapper.kt          # Maps raw status/location text to TrackingStage & 5-step milestone index
│   ├── prefs/SettingsDataStore.kt   # Language ("bn"/"en"/"system"), refresh interval, alerts, onboarding flags
│   └── repository/TrackingRepository.kt # Orchestrates fetch, dedup, silent re-import, notifications, watcher sync
├── notifications/
│   └── ParcelNotificationHelper.kt  # Channels + localized update & persistent watching notifications
├── service/
│   ├── BootReceiver.kt              # Resumes watching after reboot / app update
│   ├── ParcelWatchService.kt        # Foreground dataSync service with safe startForeground & Android 15 onTimeout
│   ├── ParcelWatchWorker.kt         # WorkManager fallback/periodic worker
│   └── WatcherCoordinator.kt        # Starts/stops service + WorkManager safely based on active international count
├── ui/
│   ├── MainViewModel.kt             # StateFlows for parcels, active tab, settings, refreshing, UiEvents (undo delete, etc.)
│   ├── components/
│   │   ├── PostalCanvasKit.kt       # Paper texture, airmail chevron borders, perforated stamps, postmark seals, wax pills, dividers
│   │   ├── RouteCard.kt             # Origin stamp <-> animated dashed flight arc + plane <-> BD ৳৫ stamp
│   │   ├── TrackingProgressStepper.kt # 5-milestone stepper + mini 5-dot bar + timeline node icons + skeleton card
│   │   ├── ConfettiCanvas.kt        # Celebration confetti overlay on Delivered parcels
│   │   └── PostcardShareDialog.kt   # Live rendered vintage postcard preview modal with Share as Image & Copy ID
│   ├── mascot/
│   │   ├── DakbhaiMascot.kt         # Procedural animated postman-bird mascot (HAPPY, EXCITED, SLEEPY, WORRIED, PARTY)
│   │   └── DakbhaiPostalScene.kt    # Contextual postal scenes (POSTBOX_WATCH, EMPTY_LETTERBOX, STAMP_DESK, AIRMAIL_FLIGHT, DOORSTEP_DELIVERY, WAX_SEAL_CELEBRATION)
│   ├── screens/
│   │   ├── HomeScreen.kt            # Postcard greeting header, Intl/Domestic tabs, summary cards, pull-to-refresh, FAB
│   │   ├── AddParcelBottomSheet.kt  # Unified Intl/Domestic add sheet, live S10 validation, clipboard paste, nickname
│   │   ├── ParcelDetailScreen.kt    # 5-step stepper, route card, mascot status card, actions (Refresh/Copy/Postcard), postal ledger timeline
│   │   ├── DomesticParcelDetailScreen.kt # Domestic postcard header, Copy/Share Postcard/Mark Delivered, portal toggle, strict WebView
│   │   ├── SettingsScreen.kt        # Grouped vintage cards: Language, Tracking & Alerts, Data & Info
│   │   └── AboutScreen.kt           # Brand hero, how-it-works card, Dhaka GPO seal, privacy note
│   └── theme/
│       ├── Color.kt                 # Full Vintage Postcard palette tokens
│       ├── Theme.kt                 # Light-only Material 3 ColorScheme + crisp die-cut Shapes
│       └── Type.kt                  # Bundled full Bengali+Latin static TTFs + generous Bengali line heights
└── util/
    ├── AppConfig.kt                 # Endpoint URLs, timeouts, refresh interval options
    ├── CountryCatalog.kt            # Full ISO 3166-1 alpha-2 catalog + Bengali names + flag emoji converter
    ├── PostcardShareRenderer.kt     # 1200x760 vintage postcard Bitmap renderer + FileProvider PNG share intent
    ├── TimeFormatter.kt             # Asia/Dhaka date formatting, Bengali digits, step gaps, relative times, title-case locations
    ├── TrackingIdValidator.kt       # UPU S10 (2 letters + 9 digits + 2 letters) validator & service prefix descriptions
    └── TrackingStageLabels.kt       # Localized friendly titles & stepper labels
```

---

## 4. Visual Design System (Vintage Postcard Aesthetic)

### Color Palette (`Color.kt`)
- **Paper & Surfaces:**
  - `PostcardPaper`: `#F6EFE1` (warm aged cotton background)
  - `CrispIvory`: `#FFFBF2` (postcard surface)
  - `KraftTan`: `#E9D8BE` (subtle containers / tab tray / chips)
  - `VintageBorder`: `#DECDAE` (card borders)
  - `LedgerRule`: `#E4D6BC` (horizontal ruled divider lines)
- **Heritage Postal Accents:**
  - `PostalCrimson`: `#C23B2A` / soft `#F7E0DB` (primary buttons, airmail stripes, BD stamps, domestic accent, destructive actions)
  - `AirmailIndigo`: `#1D426B` / soft `#DDE7F2` (secondary accent, international flights, postmark ink)
  - `HeritagePostGreen`: `#1E6B52` / soft `#D9EDE5` (Delivered state, wax seals, celebration stamp)
  - `AntiqueBrass`: `#C48B1D` / soft `#F7EAC8` (selected FilterChips, customs state)
  - `WaxOrange`: `#C86420` / soft `#F9E5D2` (warnings / problem scans)
- **Ink Tokens:**
  - `SepiaInk`: `#2D241C` (primary text)
  - `FadedInk`: `#6B5B4D` (secondary text / metadata)
  - `StampedGrey`: `#9C8B7A` (muted ink)

### Typography (`Type.kt` — Authentic Bundled Bengali Fonts)
**Critical requirement:** Never rely on Latin-only subset fonts downloaded by default CSS endpoints. Bundle **full static `.ttf` files** verified to contain both Latin (`A`, `0`) AND Bengali (`অ` U+0985, `ক` U+0995, `০` U+09E6, `৳` U+09F3) glyphs:
- `res/font/hind_siliguri.ttf` (Regular, ~250 KB)
- `res/font/hind_siliguri_medium.ttf` (Medium, ~266 KB)
- `res/font/hind_siliguri_semibold.ttf` (SemiBold, ~272 KB)
- `res/font/hind_siliguri_bold.ttf` (Bold, ~287 KB)
- `res/font/noto_serif_bengali.ttf` (Regular serif, ~244 KB)
- `res/font/noto_serif_bengali_bold.ttf` (Bold serif, ~246 KB)
- `res/font/courier_prime.ttf` (Monospace typewriter tracking IDs)
- `res/font/playfair_display.ttf` (Latin ornamental display fallback)

**Role mapping & generous Bengali line heights** (prevents clipping vowel matras like `ি ী ে ৈ ু ূ ৃ`):
- `displaySmall`: `NotoSerifBengali` Bold `30sp / 44sp`
- `headlineMedium`: `NotoSerifBengali` Bold `23sp / 35sp`
- `headlineSmall`: `HindSiliguri` Bold `20sp / 31sp`
- `titleLarge`: `HindSiliguri` Bold `18sp / 28sp`
- `titleMedium`: `HindSiliguri` SemiBold `16sp / 25sp`
- `bodyLarge`: `HindSiliguri` Medium `15sp / 25sp`
- `bodyMedium`: `HindSiliguri` Normal `14sp / 23sp`
- `labelLarge`: `HindSiliguri` Bold `14sp / 21sp`
- `labelMedium`: `HindSiliguri` SemiBold `12sp / 19sp`
- `labelSmall`: `HindSiliguri` SemiBold `11sp / 17sp`

### Shapes & Accessibility
- Die-cut postcard corners: `8dp` (small), `10dp` (medium), `12dp` (large), `18dp` (bottom sheets).
- Every interactive control maintains a **≥ 48dp touch target**.
- Edge-to-edge rendering (`enableEdgeToEdge()`) with `WindowInsets.safeDrawing`.
- Responsive centering: content columns constrained to `widthIn(max = 640.dp)`.
- All Compose `Canvas` draws guard against `size.width <= 0f || size.height <= 0f`.

### Signature Custom Canvas Components (`PostalCanvasKit.kt`, `RouteCard.kt`)
1. **`PostcardPaperBackground`**: vertical warm paper gradient, radial corner vignette, 210 deterministic cotton grain speckles, horizontal laid-paper watermark lines every 26dp, 42 subtle cotton fibers.
2. **`AirmailChevronBorder`**: classic alternating angled red (`PostalCrimson`) & indigo (`AirmailIndigo`) diagonal stripes on ivory backing.
3. **`PerforatedStampBadge`**: scalloped paper-punched edge notches around an ivory sheet with double tinted frame, top label (`প্রেরক` / `গন্তব্য` / `আগত` / `দেশীয়`), flag emoji, monospace country code, and optional `৳৫` denomination; slightly tilted (`-3°` to `+4°`).
4. **`PostmarkCancellationSeal`**: tilted double-ring circular ink stamp (solid outer ring + dashed inner ring + two horizontal band lines) showing `ঢাকা জিপিও` / `ডাক` or `বিতরিত` / `BD`, optional 4 wavy cancellation bars, and spring "thump" mount animation.
5. **`RouteCard`**: pairs Origin perforated stamp and Bangladesh (`BD ৳৫`) stamp with an animated dashed quadratic flight arc, completed solid path, pulsing paper-plane triangle rotated along the tangent, and `বিমান ডাক` / `AIR MAIL` label.
6. **`VintagePostcardSurface`**: bordered ivory container with optional top airmail chevron edge and subtle elevation.
7. **`PostcardRuledDivider`**: hairline or dashed postcard ledger rule.
8. **`WaxSealPill`**: rounded embossed status pill with circular dot/icon badge.
9. **`PostcardCornerHeader`**: serif corner monogram (`পোস্ট কার্ড` / `POST CARD`).

---

## 5. Screen-by-Screen UI & Interaction Guide

### 1. Splash Overlay (`MainActivity.kt`)
- Displayed briefly (~800ms) on cold start (skipped when opened from a notification deep link).
- Full aged-paper background with top & bottom 8dp airmail chevron borders.
- Animated `DakbhaiPostalScene.POSTBOX_WATCH` (EXCITED mood), serif title `ডাক বন্ধু`, subtitle `আপনার প্রতিদিনের ডাকঘরের সঙ্গী`, and animated Dhaka GPO postmark seal with wavy bars.

### 2. Home Screen (`HomeScreen.kt`)
- **Header Postcard (`PostcardGreetingHeader`)**: airmail top border, interactive `POSTBOX_WATCH` mascot (mood reacts to refreshing/errors/updates/all-delivered), corner monogram `পোস্ট কার্ড`, brand title `ডাক বন্ধু`, dynamic status subtitle, Refresh icon button (International tab only, spins while refreshing), Settings gear icon button. Below a dashed rule: `শেষ দেখা হয়েছে: …` (Intl) or `সরকারি পোর্টাল` (Domestic) pill on the left + Dhaka GPO postmark seal on the right.
- **Unified Mail Type Tabs (`MailTypePostcardTabs`)**: segmented kraft tray with two 48dp buttons:
  - `আন্তর্জাতিক` (Flight icon, Indigo accent, count badge in Bengali digits)
  - `দেশীয়` (LocalShipping icon, Crimson accent, count badge in Bengali digits)
- **International Postcard Summary Card**:
  - Top airmail stripe, tilted origin flag stamp (`52×62dp`), parcel nickname (or ID), monospace tracking ID, wax-seal service pill (`রেজিস্টার্ড ডাক` / `ইএমএস এক্সপ্রেস` / `বিতরিত`), delete trash icon.
  - Compact `RouteCard` showing flight progress arc.
  - Tinted status strip (Green = Delivered, Orange = Problem, Indigo = In Transit, Tan = Pending) with friendly status title + location subtitle.
  - Optional warning banner if last network check failed.
  - Ruled divider, `MiniFiveDotProgressBar`, and relative time label.
- **Domestic Postcard Summary Card**:
  - 4dp airmail stripe, BD `৳৫` perforated stamp (`54×62dp`), nickname, monospace tracking ID, service prefix label, delete button, dashed rule, wax-seal badge (`বিতরিত` or `পোর্টালে দেখুন`), relative time.
- **Empty States**: postcard card with contextual mascot scene (`EMPTY_LETTERBOX` for Intl, `DOORSTEP_DELIVERY` for Domestic), clear Bengali explanation, and primary CTA button (`প্রথম ডাক যোগ করুন`).
- **FAB**: Crimson `ExtendedFloatingActionButton` (`নতুন ডাক`), opens `AddParcelBottomSheet` pre-selected to the active tab.
- **Pull-to-Refresh**: enabled on the International tab.
- **Delete Confirmation Dialog** + Undo Snackbar (`ফিরিয়ে আনুন`).

### 3. Add Parcel Bottom Sheet (`AddParcelBottomSheet.kt`)
- `ModalBottomSheet` with airmail top stripe, `verticalScroll` + `imePadding` so it stays usable on small screens and with the keyboard open.
- Segmented mode toggle: `আন্তর্জাতিক` / `দেশীয়`.
- Tracking ID `OutlinedTextField`: monospace font, auto-normalizes (strips spaces/hyphens, uppercases, max 13 chars), live UPU S10 validation (`2 letters + 9 digits + 2 letters`), inline helper showing detected service type + country in Bengali (or clear error message), character counter (`০/১৩`), and safe clipboard **Paste** pill button.
- Optional nickname field (`ডাকের নাম (ঐচ্ছিক)`).
- Informational postcard note explaining background polling (Intl) vs DMS portal lookup (Domestic).
- Primary submit button: `খোঁজ রাখা শুরু করুন` (Indigo, Intl) or `সংরক্ষণ করে দেখুন` (Crimson, Domestic). Navigates straight to the detail screen on add.

### 4. International Parcel Detail Screen (`ParcelDetailScreen.kt`)
- Top bar: Back button, nickname + monospace tracking ID subtitle, Delete icon.
- **Card 1 — 5-Milestone Stepper**: `বিদেশে গৃহীত` → `আগত` → `কাস্টমস খালাস` → `বিতরণের পথে` → `বিতরিত`.
- **Card 2 — Route & Hero Status Postcard**:
  - Full `RouteCard` with animated airmail arc and `বিমান ডাক` label.
  - Stage-tinted status hero card with contextual `DakbhaiPostalScene` (`WAX_SEAL_CELEBRATION`, `DOORSTEP_DELIVERY`, `STAMP_DESK`, `AIRMAIL_FLIGHT`, or `POSTBOX_WATCH`), confetti overlay when Delivered, friendly status headline, title-cased location, and raw official status text underneath.
  - Footer row: `শেষ দেখা হয়েছে: …` + animated green `বিতরিত` postmark seal with wave bars when Delivered.
- **Action Row (3 buttons, all 48dp height)**:
  - Primary Crimson: `রিফ্রেশ` (spinner while active)
  - Outlined: `কপি` (copies tracking ID + snackbar)
  - Outlined: `পোস্টকার্ড` (opens `PostcardShareDialog` with live vintage postcard PNG preview!)
- **Error Banner** (only when last network attempt failed).
- **Postal Ledger Timeline (`ডাক খতিয়ান`)**:
  - Each event card has a vertical rail + stage-specific `TimelineNodeIcon`, friendly stage title (never generic "Postal update" — clean unknown statuses show their exact wording), title-cased location, monospace formatted `Asia/Dhaka` date/time + relative time pill, hairline rule, and clean raw status wording.
  - Gaps > 24 hours between consecutive scans show a subtle pill badge (e.g., `এই ধাপে ২ দিন ৪ ঘণ্টা`).
  - When no events exist yet, shows `EMPTY_LETTERBOX` mascot + friendly `এখনো কোনো তথ্য পাওয়া যায়নি` state.

### 5. Domestic Parcel Detail Screen (`DomesticParcelDetailScreen.kt`)
- Top bar: Back, nickname + `দেশীয়` subtitle, Reload WebView, Open in Browser, **Share Postcard** icon, Delete icon.
- **Vintage Domestic Header Card**: BD `৳৫` perforated stamp, monospace tracking ID, wax-seal status (`সরকারি পোর্টাল` or `বিতরিত`), green `বিতরিত` postmark seal when Delivered, `কপি` button + `বিতরিত দেখান / চলমান দেখান` toggle button, and two portal `FilterChip`s (`মূল পোর্টাল` = `bpodms.gov.bd`, `বিকল্প পোর্টাল` = `report.dms.bdpost.gov.bd`).
- **Embedded Portal Container**: linear progress bar during load, TLS-strict `WebView` (cancels SSL errors rather than bypassing them), JS prefill for tracking ID, `onRelease` cleanup (`stopLoading()` + `destroy()`), and graceful error screen with Retry + Open in Browser.

### 6. Vintage Postcard Share Preview Dialog (`PostcardShareDialog.kt` + `PostcardShareRenderer.kt`)
- Replaces plain-text sharing across BOTH International and Domestic detail screens.
- Shows a live modal preview of the rendered **1200×760 PNG vintage postcard** framed with an airmail top border.
- **Generated PNG Anatomy (`1200 × 760 px`):**
  - Warm aged cotton paper gradient, radial corner vignette, laid watermark lines, 260 subtle speckles.
  - Full-width 22px alternating crimson/indigo airmail chevron borders top & bottom.
  - Double rounded frame border + authentic vertical postcard divider at `x = 736`.
  - **Left Column (message/status side):** `পোস্ট কার্ড • ডাক বন্ধু` serif header, mini dashed airmail route arc with paper-plane silhouette, wrapped parcel nickname (`StaticLayout` for proper Bengali shaping), dashed-border monospace tracking ID stamp box, tinted status card (headline + location + date/time), and 5-dot progress bar (Intl) or `বাংলাদেশ ডাক বিভাগ • দেশীয় ডাক` footer (Domestic).
  - **Right Column (stamp side):** Scalloped perforated postage stamps (Origin + BD `৳৫` for Intl; large heritage BD `৳৫` stamp for Domestic), overlapping tilted circular `ঢাকা জিপিও` postmark seal with 4 wavy cancellation bars, classic ruled lines for Mail Service & Postal Route, and subtle `ডাক বন্ধু • বাংলাদেশ ডাক ট্র্যাকার` watermark footer.
  - Loads bundled `noto_serif_bengali_bold`, `hind_siliguri*`, and `courier_prime` TTFs via `ResourcesCompat.getFont`.
- **Sharing Mechanism:** writes `cacheDir/shared_postcards/dak_bondhu_<id>.png`, wraps URI via `FileProvider`, attaches short caption text + `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION`, launches `Intent.ACTION_SEND` (`image/png`).

### 7. Settings Screen (`SettingsScreen.kt`)
Organized cleanly into 3 vintage ruled sections with zero debug clutter:
1. **ভাষা ও প্রদর্শন (`Language`)**: airmail-topped card with 3 `FilterChip`s: `বাংলা`, `English`, `ফোনের ভাষা` (`System`). Switching language saves to both DataStore and the sync `SharedPreferences` mirror and calls `recreate()` so every Activity, Dialog, and BottomSheet updates immediately.
2. **খোঁজ ও বিজ্ঞপ্তি (`Tracking & Alerts`)**: grouped postcard card separated by dashed rules:
   - Background refresh interval (`1h`, `2h`, `4h`, `6h`, default `2h`)
   - Notifications `Switch`
   - Background reliability (battery optimization status pill / shortcut to Android settings)
3. **তথ্য ও সংরক্ষণ (`Data & Info`)**: grouped postcard card:
   - `ডাক বন্ধু সম্পর্কে` (opens `AboutScreen`)
   - `সব ডাকের তালিকা মুছুন` (crimson destructive action with confirmation dialog)
- Footer: subtle indigo Dhaka GPO cancellation seal with wavy bars.

### 8. About Screen (`AboutScreen.kt`)
- Centered `POSTBOX_WATCH` mascot scene, serif `ডাক বন্ধু` title, tagline, airmail-topped `কীভাবে কাজ করে` postcard card explaining both Intl & Domestic tracking, Dhaka GPO postmark seal with wavy bars, and local-only privacy notice.

---

## 6. Data Layer, Parsing, Validation & Deduplication

### Room Database Schema (Version 5, `DakBondhuDatabase.kt`)
- **Table `parcels`** (`TrackedParcelEntity`):
  - `trackingId` (PK), `nickname`, `sendingCountryCode`, `isDelivered`, `trackingStage`, `latestStatus`, `latestLocation`, `latestEventTime`, `hasFetchedOnce`, `lastUpdatedEpochMs`, `lastFetchedAt`, `lastNotifiedEventKey` (nullable), `fetchState` (`IDLE`/`SUCCESS`/`NO_DATA`/`PARSE_FAILED`), `mailType` (`INTERNATIONAL`/`DOMESTIC`), `lastError` (nullable), `rawHtml` (kept nullable for v1–v5 schema compatibility; no longer written or displayed), `createdAtEpochMs`.
- **Table `parcel_events`** (`ParcelEventEntity`):
  - Composite PK `(trackingId, eventHash)` + UNIQUE index on `(trackingId, eventHash)` + FK `trackingId -> parcels.trackingId` (`ON DELETE CASCADE`).
  - Columns: `trackingId`, `eventHash`, `timestampText`, `eventEpochMs`, `statusText`, `locationText`, `trackingStage`, `sortOrder`, `discoveredAtEpochMs`.
- **Non-destructive migrations:** `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4` (removes legacy malformed HTML/fallback `"Postal update"` rows, resets `hasFetchedOnce = 0`, `lastFetchedAt = 0`, `lastNotifiedEventKey = NULL` so re-import is silent), and `MIGRATION_4_5` (adds `mailType`).

### Single Strict Parser Pipeline (`BdPostHtmlParser.kt`)
1. Strip BOM and trim. Empty or `""` → `NO_DATA`, zero events.
2. Decode JSON string once via strict RFC-compliant `parseJsonStringStrict(...)` (falls back to single-pass unescape only if malformed, still gated by sanitizer).
3. Parse HTML with `Jsoup.parse(...)` and select `table#tbl_result`. If missing → `NO_DATA` (when text says "no data"/"no record"/"not found") or `PARSE_FAILED`, **never** creating a fallback plain-text event.
4. Map column headers dynamically (`Event Date`, `Origin`, `Location`, `Status`) with positional fallback (`0, 1, 3, 4`).
5. **Mandatory Sanitizer (`isSanitizedEvent`)**: rejects any row where `dateText` or `statusText` is blank, any field contains `<`, `>`, `\`, `\r`, `\n`, `\t`, `\u00A0`, `&nbsp;`, `&lt;`, or literal escape text (`\\r`, `\\n`, `\\t`), or date fails strict `dd-MM-uuuu HH:mm:ss` parsing in `Asia/Dhaka`.
6. **Strong Deduplication Key:**
   ```kotlin
   "$epochMs|${location.trim().lowercase(Locale.US)}|${status.trim().lowercase(Locale.US)}"
   ```
   Enforced by: (a) `distinctBy { eventKey }` in parser, (b) UNIQUE index + `OnConflictStrategy.IGNORE` in Room, and (c) `distinctBy { dedupKey }` at display time in `ParcelWithEvents.orderedEvents`.
7. **Origin Country Resolution:** prefers the 2-letter UPU S10 suffix (unless `BD`) over HTML origin text.

### Silent First Fetch & Notification Policy (`TrackingRepository.kt`)
- Fires a notification **only when ALL are true**:
  - `settings.notificationsEnabled == true`
  - `parcel.hasFetchedOnce == true` (first fetch / post-migration re-import is silent!)
  - `newEvents.isNotEmpty()`
  - `newEvents.first().eventHash != parcel.lastNotifiedEventKey`
- Two notification channels:
  - Quiet foreground watch channel (`Parcel Watch Service`)
  - Alert channel (`Postal Movement Alerts`) using friendly stage titles (e.g., `আগত ডাক: <nickname>`) while preserving raw official status wording in the expanded body.

---

## 7. Localization & Bengali Tone Guidelines

- **Default language:** Bengali (`"bn"`). Language changes persist in DataStore + `SharedPreferences` mirror and apply in `MainActivity.attachBaseContext(...)` so every Compose tree, Dialog, AlertDialog, and ModalBottomSheet renders consistently in the chosen language.
- **Bengali copy tone:** warm, concise, natural Bangladeshi Bengali (avoid literal machine-translations and awkward English-Bengali parentheticals). Examples:
  - `"বিতরিত"` (not "ডেলিভার্ড")
  - `"আগত ডাক"` (not "আগত (ইনকামিং)")
  - `"কাস্টমস খালাস হয়েছে"` (not "কাস্টমস ছাড়পত্র সম্পন্ন")
  - `"বিতরণের পথে"` (not "ডেলিভারি পথে")
  - `"ডাকের নাম (ঐচ্ছিক)"` (not "ডাকনাম")
  - `"ডাকঘরের তথ্য আনা হচ্ছে…"` (not "পোস্ট অফিসের সাথে যোগাযোগ হচ্ছে…")
  - Consistent brand naming: `"ডাক বন্ধু"` everywhere in UI copy.
- **Digits & Dates:** `TimeFormatter.toBanglaDigits(...)` converts numerals (`০–৯`) across counts, relative timestamps, step durations, and `Asia/Dhaka` display dates when Bengali is active.

---

## 8. Key Verification Tests
- `ExampleRobolectricTest`:
  - Localized stage label verification (`INCOMING` = `"Incoming"` / `"আগত ডাক"`).
  - `PostcardShareRenderer` generates non-empty 1200×760 PNGs for both International and Domestic mail with Bengali text.
  - Refreshing identical JSON 10 times keeps strictly 1 event and fires 0 notifications.
  - Notification title/body formatting preserves friendly title + raw status.
  - `MIGRATION_3_4` deletes malformed/gibberish rows, keeps clean events & nicknames, and re-imports silently.
  - Domestic parcels are skipped by `refreshAll()` and toggle Delivered cleanly.
  - Default language is `"bn"`.
- `CrashRegressionTest`:
  - Full Compose UI navigation tour (Splash → Tabs → Settings → About → Add Intl Parcel → Detail → Copy → Postcard Share Dialog open/close → Add Domestic Parcel → Domestic Detail → Copy → Toggle Delivered).
  - Language toggle recreate (`bn` → `en` → `bn`) without crashing.
  - Migrations from legacy V1 and V2 databases to V5.
  - `ParcelWatchService` create/start/timeout/destroy lifecycle safety.
