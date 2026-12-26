# Dak Bondhu (ডাক বন্ধু) — Complete Application & Architecture Specification

## 1. Executive Summary
**Dak Bondhu** (ডাক বন্ধু, meaning "Mail Friend") is an Android application designed for tracking international and domestic mail handled by **Bangladesh Post (বাংলাদেশ ডাক বিভাগ)**. It is built natively with Kotlin and Jetpack Compose, featuring a vintage postal aesthetic (cream postcard paper texture, airmail chevron borders, authentic rubber cancellation stamps, and postage stamp cards) guided by the postal duck mascot **Dakbhai**.

---

## 2. Technical Stack & Core Dependencies
- **Language**: Kotlin 2.0.21
- **UI Framework**: Jetpack Compose with Material 3 (M3)
- **Minimum SDK**: API 26 (Android 8.0 Oreo)
- **Target SDK**: API 35 (Android 15)
- **Build System**: Gradle 8.11.1 (Kotlin DSL) with Android Gradle Plugin 8.7.2
- **Local Persistence**: Room Database (version 2.6.1) with KSP annotation processor
- **Background Orchestration**: AndroidX WorkManager (version 2.10.0) with Expedited Unique Periodic Work
- **Networking & Parsing**: OkHttp 4.12.0 and Jsoup 1.18.1 for HTML parsing
- **Preferences**: Jetpack DataStore Preferences
- **Image Sharing**: Native Android Canvas / Bitmap FileProvider pipeline (`PostcardShareRenderer`)
- **Typography**: Locally bundled static Google Fonts (`hind_siliguri` and `noto_serif_bengali`)

---

## 3. Architecture & Codebase Structure
The project follows MVVM (Model-View-ViewModel) and Clean Architecture:

```
app/src/main/java/com/example/
├── MainActivity.kt                     # Single Activity, edge-to-edge Compose entry point
├── DakBondhuApp.kt                     # Application class initializing WorkManager & channels
├── data/
│   ├── api/
│   │   ├── BdPostApiClient.kt         # OkHttp client querying Bangladesh Post IPS web portal
│   │   └── ParserModels.kt            # Data models for raw and parsed scan events
│   ├── db/
│   │   ├── DakBondhuDatabase.kt       # Room database definition with schema migrations (1 -> 4)
│   │   ├── ParcelDao.kt               # Room DAOs with Flow streams and atomic transactions
│   │   └── Entities.kt                # TrackedParcelEntity & ParcelEventEntity
│   ├── parser/
│   │   ├── BdPostHtmlParser.kt        # Jsoup table parser extracting events, locations, and stages
│   │   └── TrackingStage.kt           # Normalized 5-stage postal milestones & problem states
│   └── repository/
│       ├── TrackingRepository.kt      # Central repository managing DB sync, refresh, and alerts
│       ├── SettingsDataStore.kt       # User preferences (language, refresh interval, alerts)
│       └── WatcherCoordinator.kt      # WorkManager scheduler for periodic and manual refresh
├── notifications/
│   └── ParcelNotificationHelper.kt    # Notification channel manager, mascot icons, collapsed & expanded layouts
├── ui/
│   ├── components/
│   │   ├── AirmailBorder.kt           # Vintage red/blue angled chevron airmail stripes
│   │   ├── PostalBackground.kt        # Textured parchment paper background (#FFFDF7)
│   │   ├── PostmarkStamp.kt           # Circular Dhaka GPO rubber cancellation postmark
│   │   ├── PostageStampCard.kt        # Perforated postage stamp parcel item card
│   │   ├── MascotDuckView.kt          # Animated 3D Dakbhai postman bird mascot
│   │   └── StepperBar.kt              # 5-milestone horizontal postal progress tracker
│   ├── dialogs/
│   │   ├── AddParcelBottomSheet.kt    # Input sheet with S10 validation and paste shortcut
│   │   ├── PostcardShareDialog.kt     # High-res vintage postcard generator and sharing sheet
│   │   └── BatteryOptimizationDialog.kt # Background reliability guidance sheet
│   ├── screens/
│   │   ├── HomeScreen.kt              # Dual-tab host (International & Domestic DMS)
│   │   ├── ParcelDetailScreen.kt      # Detailed timeline ledger and postcard export
│   │   ├── DomesticPortalScreen.kt    # Integrated WebView for bpodms.gov.bd with cookie persistence
│   │   └── SettingsScreen.kt          # Grouped preferences (Language, Tracking & Alerts, Data & Info)
│   └── theme/
│       ├── Color.kt                   # Vintage postal color palette (Navy, Terra Cotta, Cream, Ochre)
│       ├── Theme.kt                   # MaterialTheme configuration
│       └── Type.kt                    # Bengali & English typography scales
└── util/
    ├── CountryCatalog.kt              # ISO country codes, flags, and English/Bengali country names
    ├── PostcardShareRenderer.kt       # 1080x720 vintage postcard PNG bitmap renderer
    ├── TimeFormatter.kt               # Asia/Dhaka timezone formatting, Bengali digits, title-casing
    ├── TrackingIdValidator.kt         # Universal Postal Union S10 format validator
    └── TrackingStageLabels.kt         # User-friendly localized stage titles and descriptions
```

---

## 4. Postal Tracking Engine & APIs
### 4.1 International Mail (IPS Portal)
- **URL**: `http://ipsbd.bdpost.gov.bd/`
- **Method**: HTTP POST with form data (`Item_No=<TRACKING_ID>&Search=Search`)
- **Format**: Universal Postal Union (UPU) S10 13-character identifier:
  - 2 uppercase prefix letters (e.g. `RR` registered, `EE` express EMS, `CP` parcel)
  - 9 digits
  - 2 uppercase country letters (e.g. `MV` Maldives, `GB` Great Britain, `US` United States)
- **Parsing**: `BdPostHtmlParser` cleans HTML tags, strips script fragments, normalizes uppercase text, and extracts:
  - Timestamp (converted to epoch ms in `Asia/Dhaka`)
  - Location (title-cased, preserving acronyms such as `DHAKA AIRPORT SORTING OFFICE` -> `Dhaka Airport Sorting Office`)
  - Official status text (e.g., `Incomming`, `Receive item at delivery office`)
  - Normalized stage (`TrackingStage` enum)
- **De-duplication**: Events are hashed by `epochMs|normalizedLocation|normalizedStatus` to ensure 100% duplicate-free ledgers.

### 4.2 Domestic Mail (DMS Portal)
- **URL**: `https://bpodms.gov.bd/`
- **Method**: Interactive WebView integration supporting direct search queries and session cookies.
- **Identifiers**: Bangladesh Post domestic tracking IDs (e.g. `DP743148498BD`).

---

## 5. Notification Architecture
### 5.1 Status Bar Small Icon (`ic_stat_dakbhai.xml`)
- Monochrome white vector (`#FFFFFF`) on transparent viewport (`108x108` viewBox at `24dp x 24dp`).
- Features the **Dakbhai duck mascot**:
  - Peaked postman cap with emblem cutout and brim arch
  - Symmetrical smiling eyes rendered via transparent `evenOdd` cutouts
  - Orange diamond beak silhouette
  - Plump body with wings and webbed feet
  - Mailbag cross-strap and satchel clasp on right hip
  - Surrounded by an outer circular postal badge rim

### 5.2 Notification Shade Large Icon (`setLargeIcon`)
- Dynamic 64dp/96px circular badge bitmap generated in `ParcelNotificationHelper`.
- Renders `ic_launcher_background` (warm golden sunburst) clipped inside a circle with `ic_launcher_foreground` (full-color 3D duck mascot).

### 5.3 Collapsed vs. Expanded Display
- **Collapsed View**:
  - **Title**: `"$friendlyTitle: $displayLabel"` (e.g., `Incoming: Gift for Rafi` or `আগত ডাক: রাফির উপহার`).
  - **SubText**: Universal Postal Union Tracking ID (e.g., `RR123456789MV`).
  - **Content Text**: Single-line location & short time (e.g., `Dhaka Airport Sorting Office • 15 Dec 6:13 AM`).
- **Expanded View (`BigTextStyle`)**:
  - **Header**: Current status with official terminology (e.g. `📦 Current Status: Incoming (Official: Incomming)` or `📦 বর্তমান অবস্থা: আগত ডাক (অফিসিয়াল: Incomming)`).
  - **Location**: `📍 Location: Dhaka Airport Sorting Office`.
  - **Date & Time**: Formatted in `Asia/Dhaka` time (e.g. `🕒 Date & Time: 15 Dec 2026, 6:13 AM`).
  - **Route**: Origin country with flag emoji to destination (e.g. `✈️ Route: Maldives 🇲🇻 → Bangladesh 🇧🇩`).
  - **Tracking ID**: `🏷️ Tracking ID: RR123456789MV`.
  - **Recent Scan History**: Chronological bullet points of previous scans with dates and locations.

---

## 6. Continuous Integration & Release Engineering
### 6.1 GitHub Actions Workflow (`.github/workflows/release.yml`)
- **Triggers**: Push to `main` (ignoring documentation edits), pushed tags matching `v*`, and manual `workflow_dispatch`.
- **Environment**: Ubuntu Latest with Temurin JDK 17 and Gradle Build Action caching.
- **Quality Gates**: Executes `./gradlew testDebugUnitTest lintDebug --no-daemon`. Releases are blocked if any test fails or lint error is detected.

### 6.2 Seamless APK Updates & Persistent Signing
- **Problem Solved**: Ephemeral CI builds previously regenerated random RSA keys via `keytool -genkeypair`, causing `INSTALL_FAILED_UPDATE_INCOMPATIBLE: signatures do not match` when installing newer builds over older ones.
- **Architecture**:
  - The repository stores a permanent base64-encoded debug keystore (`debug.keystore.base64`, valid through **May 05, 2054**, SHA-256 `93:A7:60:9A:2D:51:6B:70:AE:C1:CE:01:1C:9B:04:DD:B2:26:FE:3A:53:3A:67:A8:A1:50:96:6B:7E:48:C0:1B`).
  - When no custom `KEYSTORE_BASE64` production secret is provided, the release workflow decodes `debug.keystore.base64` and signs the final aligned APK with `apksigner`.
  - Result: Every release published from GitHub Actions carries the identical cryptographic certificate. Users update directly over existing installs without uninstalling or losing data.
  - Whitelisted in `.gitignore` via `!debug.keystore.base64`.

---

## 7. In-App GitHub Releases Update System
- **Endpoint**: Directly queries GitHub Releases API: `https://api.github.com/repos/prapanbiswas/Dak-Bondhu/releases/latest`.
- **UpdateManager & VersionComparator**:
  - Resolves repository owner (`prapanbiswas`) and repo (`Dak-Bondhu`) via `BuildConfig`.
  - Compares semantic versioning (`v1.2` vs `1.0.1`) and CI build suffixes (`v1.0.1-build12` vs build code).
  - Identifies target `.apk` assets and file sizes (~2.8 MB).
- **UI Presentation**:
  - **HomeScreen Banner (`AppUpdateBanner`)**: Vintage postal telegram notification banner with mini 5T commemorative stamp and one-tap update trigger.
  - **Update Dialog (`AppUpdateDialog`)**: Telegram modal with airmail chevrons, postmark seal, current vs latest version indicator, changelog, download progress bar, and "Install Now" action.
  - **Settings Screen Edition Hub**: Live update check row with real-time status indicators (Idle, Checking, Up-to-Date, Update Available).
- **Fast In-App Download & Package Installer**:
  - Streams APK file to `cacheDir/apk_updates/` using OkHttp with byte-progress reporting.
  - Fires `Intent(Intent.ACTION_VIEW)` with `FileProvider` (`application/vnd.android.package-archive` and `FLAG_GRANT_READ_URI_PERMISSION`).
  - Seamlessly updates existing installations in place without data loss.

---

## 8. Philatelic Stamp Design System
- **Bangladesh Historic Commemorative Stamps (`BangladeshCommemorativeStamp`)**:
  - Scalloped perforated border, dual inner border with corner rosettes, Bangladesh Post title plate, Bengali denomination plate (`১০প`, `২০প`, `৫০প`, `১ট`, `৫ট`, `১০ট`), central philatelic artwork, and authentic wavy postmark cancellation lines.
  - Displayed in the Philatelic Stamp Album in Settings, empty postcard states, and parcel detail headers.
- **Stage-Based Transit Cachets & Wax Seals**:
  - **Delivered**: 3D embossed Golden/Red Wax Seal stamp (`DeliveredWaxSealStamp`) featuring Dakbhai duck silhouette.
  - **Customs Clearance**: Vintage green ink octagonal inspection rubber stamp (`CustomsClearanceStamp`).
  - **Out for Delivery**: Scarlet EMS speed post boxed cachet (`ExpressSpeedPostCachet`).
  - **Incoming / Transit**: Classic blue French aerogramme airmail label (`AirmailParAvionLabel`).

---

## 9. Verification & Testing Standards
- **JVM Robolectric Tests (`ExampleRobolectricTest.kt` & `CrashRegressionTest.kt`)**:
  - Pinned to `@Config(sdk = [34])` for deterministic JVM testing across both JDK 17 (CI environment) and JDK 21.
  - Tests verify zero-leak refresh cycles, S10 validation, HTML parser de-duplication, database migration integrity, natural Bengali copy, postcard share PNG rendering, notification collapsed and expanded layouts, largeIcon delivery, `VersionComparator` semver and build checks, and `AppReleaseInfo` size formatting.
- **Lint Standards**: Zero warnings or errors in `./gradlew lintDebug`.
