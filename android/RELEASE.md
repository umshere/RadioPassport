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
    - **App icon, feature graphic & 4 phone screenshots (`1080×2400` PNG):** uploaded via Asset Library (`ic_launcher-playstore.png`, `feature-graphic-1024x500.png`, `screenshots/01..04`) and saved as draft (`Draft saved`, 0 errors).
    - **Short & full description:** saved as draft on Main store listing (always free, no login, no ads).
4. **Completed vs. Pending Status (2026-12-07):**
   - **Completed:**
     - Organization verification (D-U-N-S `152582845`, identity, website, trader status, emails, phones, \$25 fee).
     - App created (`Elsewhere`, `com.elsewheremusic.app`, App ID `4976210409344652220`, Free App).
     - Play App Signing active (`B6:52:0A:7C:7A:78:37:B0:22:89:39:D5:28:2C:5C:47:BB:21:46:77:5D:72:50:BB:17:19:48:68:13:50:96:83`) and added to `public/.well-known/assetlinks.json`.
     - App Content declarations **100% completed** (10 of 12 dashboard setup tasks checked: Privacy policy, Ads = No, Sign in details = No restrictions, Advertising ID = No, Government apps = No, Financial features = None, Health = None, Target audience = 13+, Data safety = No collect/share, IARC Content rating = ESRB 10+ / Play 3+, App-level Trader status + Terms URL `https://miraiseasonsgroup.com/terms/`).
     - **Main store listing** (`/store-listings/default/edit`): text draft (`Elsewhere`, 72-char short description, 1,123-char full description) plus all **6 store graphics** (`ic_launcher-playstore.png`, `feature-graphic-1024x500.png`, and `screenshots/01..04`) uploaded and saved as draft (`Draft saved`).
     - **Internal testing release draft (`1 (1.0)`):** uploaded signed `android/app/build/outputs/bundle/release/app-release.aab` (10,246,084 bytes) with `en-US` release notes and saved as draft (`Create a new release` checked off on `/app-dashboard`; not rolled out live).
   - **Pending:**
     - **Store settings** (`/store-settings`): click Edit on category → **Music & Audio**, click Edit on contact details → `hello@miraiseasonsgroup.com` + `https://elsewheremusic.com/` (the Edit `<modal>` stayed empty under JS click and needs one manual click in Chrome), then finalize **Set up your store listing** once Store settings is saved.
     - **Testing & rollout:** under **Testing → Internal testing**, finish **Select testers** and **Preview and confirm the release** when ready (and complete any **Foreground service permissions** / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` form under *App content* if Play Console unlocks it upon previewing or promoting to Production; `/app-content/overview` currently shows `"You're all caught up"`).
     - **Web deploy for App Links:** deploy updated `public/.well-known/assetlinks.json` via `npm run ship` (when ready to go live on Play Store).
