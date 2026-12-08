# Handoff to Antigravity: Android work and the move to Mirai (2026-12-07)

From: Claude Code, for Ums. You own the Android work. Claude will own the Cloudflare port.

## What is planned
1. Move the repo from `umshere/RadioPassport` to the `miraiseasonsgroup` GitHub org.
2. Build a test copy of the web app on Cloudflare Workers (Mirai Seasons Group account).
3. Switch `elsewheremusic.com` to it later, only when Ums says so. Vercel stays live until then.

None of these has started.

## State of this checkout when written
- Branch `main`, 1 commit ahead of and 12 behind `origin/main` (last fetched state).
- Unpushed commit: `8d785a1` (native Android app).
- 61 entries in `git status`: Android sources and assets, docs, `readme.md`, `AGENTS.md`, `CLAUDE.md`, `public/.well-known/assetlinks.json`, `tmp/`. This file adds one more.

## What we need from you
1. Finish or pause at a clean point.
2. Move your work off `main` onto a branch (for example `android/native-app`), including commit `8d785a1`, and commit it.
   - Do not commit `tmp/`, keystores, `keystore.properties`, `local.properties` or any key. The repo is **public**.
   - Do not reset, clean or force-push. Ask Ums before pushing.
3. Add a short "Report back" section below with:
   - branch name and last commit, and whether it is pushed
   - build and test results
   - where the signing keystore is kept (location only, no passwords)
   - which Play Console account the app will be published under (Mirai or personal)
   - why `public/.well-known/assetlinks.json` changed, and whether it must be deployed to the web before a release

## Boundaries
- You: `android/` and Android docs.
- Claude: Cloudflare port, in a separate worktree from `origin/main`.
- Do not deploy the web app (`npm run ship`) without Ums.

## What the app depends on (the Cloudflare port must keep these working)
- Host `https://elsewheremusic.com`
- `/api/radio-catalog`, `/api/station`, `/api/now-playing`, `/api/keeper` (found by searching the Android sources; add any we missed)
- Share links under `/t/`
- `/icons/artwork-512.png` (Cast artwork)
- `/.well-known/assetlinks.json` (app links)

If you add a new endpoint or web asset, list it in your report.

## After the repo moves
The remote URL will change. GitHub redirects the old one, but update it with:
`git remote set-url origin https://github.com/miraiseasonsgroup/RadioPassport.git`

## Report back
- **Branch & push status:** `android/native-app`, code commits `8d785a1` -> `c6e7139` -> `87b5702` plus this Play Console / App Signing update commit. **Not pushed** — waiting for Ums's go-ahead before pushing or changing any remotes. (Local `main` still sits at `8d785a1` untouched; no resets, cleans, or force-pushes were run.)
- **Build & test results (verified on current `android/native-app`):**
  - Android unit tests (`./gradlew testDebugUnitTest`): **17 / 17 passed** (`ElsewhereModelsTest`: 0 skipped, 0 failed — covers curated regional streams, URL deduplication, quality ranking, State/City region chips, Haversine `nearbyStations`, Indian/global search aliases + fuzzy ranking, `StreamHealthTracker`, and multi-filter `HallUiState`).
  - Android Compose UI test compilation (`./gradlew compileDebugAndroidTestKotlin`): **passed** (`ElsewhereUiTest`, including `dockErrorRecoveryAndDeskNearbyStationsWork` and `atlasCountryDrilldownShowsLanguageChipsAndSelectsMalayalam`).
  - Web regression tests (`npm test`): **82 files / 773 tests passed**.
  - Debug APK (`./gradlew assembleDebug`): `android/app/build/outputs/apk/debug/app-debug.apk` (**27M**).
  - Signed Play Store AAB (`./gradlew bundleRelease`): `android/app/build/outputs/bundle/release/app-release.aab` (**9.8M**, R8 minified + lint-verified, signed by `CN=Vineetha Umesh, OU=Elsewhere, O=Mirai Seasons Group LLC, ST=Illinois, C=US`, Upload Key SHA-256 `52:F7:DF:98:94:0E:3E:7D:20:78:9B:45:D0:26:7E:29:B0:CD:E0:95:26:93:8C:18:09:77:7F:78:08:3D:59:26`).
  - Excluded from git (confirmed unstaged/ignored): `tmp/`, `android/keystore.properties`, `android/local.properties`, `.jks` keystores, and `.env*`.
- **Signing keystore location (no secrets in git):** `/Users/umeshmc/.android/elsewhere-upload.jks` (prior key backed up at `/Users/umeshmc/.android/elsewhere-upload-bak.jks`), wired locally via gitignored `android/keystore.properties` (plus CI env vars supported in `android/app/build.gradle.kts`).
- **Play Console account & App status:**
  - **Organization:** `MIRAI SEASONS GROUP LLC` (Illinois, D-U-N-S `152582845`)
  - **Account Owner:** `developer@miraiseasonsgroup.com` · **Developer Account ID:** `6371021912164004314`
  - **App:** `Elsewhere` (`com.elsewheremusic.app`) · **App ID:** `4976210409344652220` · **Public email:** `hello@miraiseasonsgroup.com` · **Website:** `https://elsewheremusic.com/`
  - **Play App Signing SHA-256:** `B6:52:0A:7C:7A:78:37:B0:22:89:39:D5:28:2C:5C:47:BB:21:46:77:5D:72:50:BB:17:19:48:68:13:50:96:83`
- **Completed vs. Pending (as of 2026-12-08):**
  - **Completed setup, Web rollout & Internal testing:** Org & ID verifications + \$25 fee; `Elsewhere` app created; Play App Signing active (`B6:52:...`); `public/.well-known/assetlinks.json` (with **both** `B6:52:...` and `52:F7:...`) and the expanded catalog/failover upgrades are **live on Web** (`9b10aca` at `https://elsewheremusic.com`, returning `80` Malayalam stations); **12 of 12** initial app setup tasks completed on `/app-dashboard`; **Internal testing** track is **Active** on release `2 (1.0.1)` (`https://play.google.com/apps/internaltest/4699525775740189031`); and version **`3 (1.0.2)`** (`10,325,991` bytes `.aab`, `5.1 MB` new / `421 KB` update) is built (`17/17` unit tests), uploaded, parsed with `0` blocking errors (1 non-blocking native debug symbols warning), and staged ready on `/tracks/4699525775740189031/releases/3/review`.
  - **Latest Android upgrade built in `3 (1.0.2)` (building on `2 (1.0.1)`):**
    1. `CuratedStations.kt` expanded from 14 to **32 live-verified HTTPS streams** (missing Akashvani Kerala & Lakshadweep centers including Kozhikode, Thrissur, Manjeri, Devikulam, Kavaratti, FM Rainbow Kochi, VB Malayalam, Raagam Classical; Radio Mango; Radio Macfast 90.4 FM; 4 Luminous Radio feeds; Radio Suno 91.7 FM & Radio Olive 106.3 FM in Qatar + `qatar`/`qa` alias + `ew-curated-luminous-radio` Thiruvananthapuram coords).
    2. `StationRanking.kt`, `SearchAliases.kt`, `ElsewhereApi.kt`, `StreamHealthTracker.kt`, `RadioPlayerController.kt`, and `ElsewhereApp.kt` (URL deduplication, HTTPS/bitrate scoring, State/City region chips, Haversine `nearbyStations`, concurrent cached search, and Dock `RETRY` / `NEXT NEARBY →` failover from `2 (1.0.1)`).
  - **Pending work:**
    1. **1-tap confirm on `3 (1.0.2)` Internal testing & Production promotion:** click **Save and publish** directly in Chrome on `/tracks/4699525775740189031/releases/3/review` (Play Console's final confirm `<modal>` renders empty under JS click); re-check `/app-content/overview` when promoting to Production in case `FOREGROUND_SERVICE_MEDIA_PLAYBACK` surfaces at that stage.
    2. **Commit & push `android/native-app`:** keep `android/native-app` pushed as `umshere` so GitHub matches `3 (1.0.2)`.
- **Why `public/.well-known/assetlinks.json` changed & deployment timing:** Updated `sha256_cert_fingerprints` to hold both Google Play's **App Signing SHA-256** (`B6:52:...`) and Vineetha's **Upload Key SHA-256** (`52:F7:...`). Does **not** block Play Console upload or Internal Testing, **must** be deployed to `https://elsewheremusic.com/.well-known/assetlinks.json` before Production rollout so `/t/*`, `/artist/*`, and `/genre/*` App Links auto-verify on Play Store installs.
- **Web endpoints & assets Android depends on (additions for the Cloudflare Workers port):**
  - **Remix data loaders (important if routing changes on Cloudflare):**
    - `GET /?_data=routes%2F_index` (home board stations, countries, genre counts)
    - `GET /artist/<id>?_data=routes%2Fartist.%24id` (artist poster page, notebook cards, related stations, photo metadata)
    - `GET /genre/<slug>?_data=routes%2Fgenre.%24slug` (24-hour Genre Sky stations, subgenres, Other skies)
  - **Exact Keeper & catalog query paths:** `GET /api/radio-catalog?stations=250`, `GET /api/radio-catalog?stations=250&q=<query>`, `GET /api/station?uuid=<uuid>`, `GET /api/now-playing?url=<streamUrl>`, `POST /api/keeper/fact`, `POST /api/keeper/ask`.
  - **Static assets & App Link routes:** `/artists/<id>.jpg` (artist portraits), `/icons/artwork-512.png` (Cast fallback artwork), `/.well-known/assetlinks.json`, plus deep-link URL routes `/t/*`, `/artist/*`, and `/genre/*`. (Requests from Android send `User-Agent: ElsewhereAndroid/1.0` and `Accept: application/json`. Atlas country & language drilldowns hit Radio Browser mirrors directly and fall back to `/api/radio-catalog`.)
