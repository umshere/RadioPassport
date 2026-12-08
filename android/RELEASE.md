# Elsewhere Android — Play Store Release Guide

## Publisher & Listing Metadata
- **Publisher / Developer Legal Name:** MIRAI SEASONS GROUP LLC (Illinois, USA · D-U-N-S `152582845`)
- **Play Console Account Owner:** `developer@miraiseasonsgroup.com`
- **Play Console Developer Account ID:** `6371021912164004314`
- **Play Console App ID:** `4976210409344652220`
- **Studio Website:** https://miraiseasonsgroup.com/
- **Product Website:** https://elsewheremusic.com/
- **Support / Public Email:** hello@miraiseasonsgroup.com
- **Privacy Policy URL:** https://miraiseasonsgroup.com/privacy/
- **Terms of Use URL:** https://miraiseasonsgroup.com/terms/
- **Application ID:** `com.elsewheremusic.app`
- **Play App Signing SHA-256:** `B6:52:0A:7C:7A:78:37:B0:22:89:39:D5:28:2C:5C:47:BB:21:46:77:5D:72:50:BB:17:19:48:68:13:50:96:83`
- **Upload Key Certificate Owner:** `CN=Vineetha Umesh, OU=Elsewhere, O=Mirai Seasons Group LLC, ST=Illinois, C=US`
- **Upload Key SHA-256:** `52:F7:DF:98:94:0E:3E:7D:20:78:9B:45:D0:26:7E:29:B0:CD:E0:95:26:93:8C:18:09:77:7F:78:08:3D:59:26`

## Signing & Keystore Setup
Release builds (`assembleRelease` / `bundleRelease`) use `android/keystore.properties` (gitignored) or CI environment variables:

- `storeFile` / `ELSEWHERE_KEYSTORE_PATH` (local upload keystore lives outside git at `~/.android/elsewhere-upload.jks`)
- `storePassword` / `ELSEWHERE_KEYSTORE_PASSWORD`
- `keyAlias` / `ELSEWHERE_KEY_ALIAS`
- `keyPassword` / `ELSEWHERE_KEY_PASSWORD`

Never commit `.jks`, `.keystore`, or `keystore.properties` files to git.

## Build & Verification Commands

```bash
cd android
JAVA_HOME=/Users/umeshmc/.local/jdk-17/Contents/Home ./gradlew \
  testDebugUnitTest \
  connectedDebugAndroidTest \
  assembleDebug \
  bundleRelease
```

The signed, R8-minified Play Store App Bundle is generated at:
`android/app/build/outputs/bundle/release/app-release.aab`

The 512×512 Wax Seal ("EW") store icon is ready at:
`android/app/src/main/ic_launcher-playstore.png`

## Verified App Links (`https://elsewheremusic.com/t/*`, `/artist/*`, `/genre/*`)
Digital Asset Links live at `public/.well-known/assetlinks.json` in the web repository and match `android:autoVerify="true"` in `AndroidManifest.xml`.
Both the Google **Play App Signing SHA-256** (`B6:52:0A:7C:7A:78:37:B0:22:89:39:D5:28:2C:5C:47:BB:21:46:77:5D:72:50:BB:17:19:48:68:13:50:96:83`) and Vineetha Umesh's **Upload Key SHA-256** (`52:F7:...`) are now recorded in `public/.well-known/assetlinks.json`. Run `npm run ship` on the web repo before Production rollout so Play Store installs auto-verify `/t/*`, `/artist/*`, and `/genre/*` links.

## Play Console Submission Checklist
1. **Organization Developer Account (`Mirai Seasons Group LLC`):** Register/use an Organization Google Play Console account (\$25 one-time fee, D-U-N-S verification for the Illinois LLC). Organization accounts can publish straight to Production after review without the personal-account 14-day / 12-tester requirement.
2. **Create the App & Enroll in Play App Signing:**
   - App name: **Elsewhere** · App · Free · Category: *Music & Audio* · Contact email: `hello@miraiseasonsgroup.com`.
   - When creating your first release, opt in to Google Play App Signing (recommended) and upload `android/app/build/outputs/bundle/release/app-release.aab`.
3. **Store Listing Assets:**
    - **App icon (`512×512` PNG):** `android/app/src/main/ic_launcher-playstore.png`
    - **Feature graphic (`1024×500` PNG):** `android/store-assets/feature-graphic-1024x500.png`
    - **Phone screenshots (`1080×2400` PNG):**
      - `android/store-assets/screenshots/01-departures-hall.png`
      - `android/store-assets/screenshots/02-artist-poster.png`
      - `android/store-assets/screenshots/03-genre-sky.png`
      - `android/store-assets/screenshots/04-the-desk.png`
    - **App icon, feature graphic & 4 phone screenshots (`1080×2400` PNG):** uploaded via Asset Library (`ic_launcher-playstore.png`, `feature-graphic-1024x500.png`, `screenshots/01..04`) and saved via **Next → Review (`Don't label assets`) → Save** (zero errors).
    - **Short & full description:** saved on Main store listing (always free, no login, no ads).
4. **Completed vs. Pending Status (2026-12-08):**
   - **Completed:**
     - Organization verification (D-U-N-S `152582845`, identity, website, trader status, emails, phones, \$25 fee).
     - App created (`Elsewhere`, `com.elsewheremusic.app`, App ID `4976210409344652220`, Free App).
     - Play App Signing active (`B6:52:0A:7C:7A:78:37:B0:22:89:39:D5:28:2C:5C:47:BB:21:46:77:5D:72:50:BB:17:19:48:68:13:50:96:83`) and live on Web (`9b10aca` at `https://elsewheremusic.com/.well-known/assetlinks.json` alongside upload key `52:F7:...`; Web also carries the expanded 32 curated streams and `80` Malayalam stations).
     - **12 of 12** initial app setup tasks checked on `/app-dashboard` (Store settings = `Music & Audio` + `hello@miraiseasonsgroup.com` + `https://elsewheremusic.com/`, all App Content declarations with 0 needing attention, IARC Content rating ESRB 10+ / Play 3+, Main store listing copy + all 6 graphics saved).
     - **Internal testing track:** `2 (1.0.1)` is Active on `Mirai Internal Testers` (`https://play.google.com/apps/internaltest/4699525775740189031`). Release **`3 (1.0.2)`** (`app-release.aab`, `10,325,991` bytes, `5.1 MB` new / `421 KB` update) expands `CuratedStations.kt` to **32 live-verified HTTPS stations** (adding missing Akashvani Kerala/Lakshadweep centers, Radio Mango, Radio Macfast 90.4 FM, Luminous Radio feeds, Radio Suno 91.7 FM, and Radio Olive 106.3 FM), is uploaded, parsed with 0 blocking errors (1 non-blocking native debug symbols warning), and is staged on `/tracks/4699525775740189031/releases/3/review`.
   - **Pending:**
     - **1-tap Internal testing publish for `3 (1.0.2)`:** click **Save and publish** directly in Chrome on `.../releases/3/review` to confirm the modal dialog (its final confirmation modal renders empty under JS click), then tap **Update** on Google Play on Android.
     - **Production rollout:** re-check *App content* if `FOREGROUND_SERVICE_MEDIA_PLAYBACK` surfaces when promoting to Production and submit Production review (`assetlinks.json` is already live on `https://elsewheremusic.com/.well-known/assetlinks.json`).

## Review Timelines, Production Release & Fast CLI Publishing
- **Review timelines (Mirai Seasons Group LLC — verified Organization account):**
  - Because `MIRAI SEASONS GROUP LLC` is a verified Organization account, there is no 14-day / 12-tester personal-account gate.
  - **Internal testing:** live in ~1–5 minutes with no human review.
  - **First Production review:** typically **2–7 days**.
  - **Subsequent Production updates (`1.0.1`, `1.0.2`, ...):** typically **a few hours to 1–2 days**.
- **Production release flow:**
  1. Bump `versionCode` and `versionName` in `android/app/build.gradle.kts` and run `JAVA_HOME=/Users/umeshmc/.local/jdk-17/Contents/Home ./gradlew testDebugUnitTest bundleRelease`.
  2. Deploy `public/.well-known/assetlinks.json` via `npm run ship` on the web repo so Google Play App Signing (`B6:52:...`) auto-verifies `/t/*`, `/artist/*`, and `/genre/*` deep links on Play Store installs.
  3. In Play Console under **Production → Countries/regions**, select target countries, upload or promote the signed `.aab`, re-check **App content** for any `FOREGROUND_SERVICE_MEDIA_PLAYBACK` prompt, and submit for review.
- **Fast CLI publishing (now available because initial `.aab` `1 (1.0)` was uploaded via the console):**
  - **One-time Google Cloud + Play Console link (~5 minutes):**
    1. In Google Cloud Console, enable **Google Play Android Developer API** on the linked project.
    2. Create a Service Account, download its JSON key to `~/.android/play-publisher.json` (never commit keys into git), and invite that service account email under Play Console → **Users and permissions** with Release Manager permissions.
  - **Option A (recommended) — Gradle Play Publisher (`com.github.triplet.play`):**
    `JAVA_HOME=/Users/umeshmc/.local/jdk-17/Contents/Home ./gradlew publishReleaseBundle` uploads the `.aab` and release notes to `internal`, `alpha`, or `production` in ~15 seconds.
  - **Option B — `fastlane supply`:**
    `fastlane supply --aab android/app/build/outputs/bundle/release/app-release.aab --track internal --json_key ~/.android/play-publisher.json` (switch `--track` to `production` when promoting).
