# Elsewhere Android — Play Store Release Guide

## Publisher & Listing Metadata
- **Publisher / Developer Legal Name:** Mirai Seasons Group LLC (Illinois, USA)
- **Studio Website:** https://miraiseasonsgroup.com/
- **Product Website:** https://elsewheremusic.com/
- **Support Email:** hello@miraiseasonsgroup.com
- **Privacy Policy URL:** https://miraiseasonsgroup.com/privacy/
- **Terms of Use URL:** https://miraiseasonsgroup.com/terms/
- **Application ID:** `com.elsewheremusic.app`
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
After enrolling in **Google Play App Signing** in Play Console, copy the **App signing key certificate SHA-256** from *Setup → App signing* into `public/.well-known/assetlinks.json` alongside the upload key fingerprint and run `npm run ship` so Play Store installs auto-verify `/t/*`, `/artist/*`, and `/genre/*` links.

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
   - **Short & full description:** describe live global radio, 60-second passport stamps, the Keeper, Artist pages, 24-hour Genre Skies, offline Passport, and Google Cast — always free, no login, no ads.
4. **App Content & Policy Declarations (Play Console → App content):**
   - **Privacy Policy:** `https://miraiseasonsgroup.com/privacy/`
   - **Data Safety:** Elsewhere collects or shares **no** personal user data (Passport stamps and catalog caches stay on-device; Keeper/AI calls send station metadata or the typed question only).
   - **Ads:** No (`Does your app contain ads?` → No).
   - **Content Rating (IARC):** Complete the short Music & Audio questionnaire.
   - **Target Audience:** General audiences (13+ / 18+, not designed for children under 13).
   - **Foreground Service Permission (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`):** Declare under *App content → Foreground service permissions* that it powers continuous background radio playback and lock-screen / notification transport controls via AndroidX Media3 `MediaSessionService`.
   - **App Access:** Free public streams, no login or credentials required.
5. **Testing → Production Rollout:**
   - Upload `app-release.aab` first to **Internal testing** to verify Play-signed installs, streaming, notifications, Google Cast, and `/t/*` deep links (after adding the Play App Signing SHA-256 to `public/.well-known/assetlinks.json` and shipping web).
   - Promote the tested release to **Production** for Google Play review (typically 1–3 days for initial org review).
   - For future releases, increment `versionCode` and `versionName` in `android/app/build.gradle.kts` before running `./gradlew bundleRelease`.
