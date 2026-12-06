# Elsewhere Android — Play Store Release Guide

## Publisher & Listing Metadata
- **Publisher / Developer Legal Name:** Mirai Seasons Group LLC (Illinois, USA)
- **Studio Website:** https://miraiseasonsgroup.com/
- **Product Website:** https://elsewheremusic.com/
- **Support Email:** hello@miraiseasonsgroup.com
- **Privacy Policy URL:** https://miraiseasonsgroup.com/privacy/
- **Terms of Use URL:** https://miraiseasonsgroup.com/terms/
- **Application ID:** `com.elsewheremusic.app`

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

## Verified App Links (`https://elsewheremusic.com/t/*`)
Digital Asset Links live at `public/.well-known/assetlinks.json` in the web repository and match `android:autoVerify="true"` in `AndroidManifest.xml`.
After enrolling in **Google Play App Signing** in Play Console, copy the **App signing key certificate SHA-256** from *Setup → App signing* into `public/.well-known/assetlinks.json` alongside the upload key fingerprint so Play Store installs auto-verify `/t/<uuid>` ticket links.
