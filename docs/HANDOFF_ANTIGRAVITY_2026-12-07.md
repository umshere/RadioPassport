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
- **Branch & push status:** `android/native-app`, last code commit `c6e7139` (parent `8d785a1` moved off `main`, followed by this handoff-report commit). **Not pushed** — waiting for Ums's go-ahead before pushing or changing any remotes. (Local `main` still sits at `8d785a1` untouched; no resets, cleans, or force-pushes were run.)
- **Build & test results (verified after final edits):**
  - Android unit tests (`./gradlew testDebugUnitTest`): **11 / 11 passed** (`ElsewhereModelsTest`: 0 skipped, 0 failed).
  - Android Compose UI tests on `medium_phone(AVD) - 16` (`./gradlew connectedDebugAndroidTest`): **10 / 10 passed** (`ElsewhereUiTest`: 0 skipped, 0 failed — includes 16-sleeve SVG `PathParser` / `Canvas` rendering and Atlas `India -> Malayalam` drilldown).
  - Web regression tests (`npm test`): **82 files / 773 tests passed**.
  - Debug APK (`./gradlew assembleDebug`): `android/app/build/outputs/apk/debug/app-debug.apk` (**27M**).
  - Signed Play Store AAB (`./gradlew bundleRelease`): `android/app/build/outputs/bundle/release/app-release.aab` (**9.8M**, signed by `CN=Vineetha Umesh, OU=Elsewhere, O=Mirai Seasons Group LLC, ST=Illinois, C=US`, SHA-256 `52:F7:DF:98:94:0E:3E:7D:20:78:9B:45:D0:26:7E:29:B0:CD:E0:95:26:93:8C:18:09:77:7F:78:08:3D:59:26`).
  - Excluded from git (confirmed unstaged/ignored): `tmp/`, `android/keystore.properties`, `android/local.properties`, `.jks` keystores, and `.env*`.
- **Signing keystore location (no secrets in git):** `/Users/umeshmc/.android/elsewhere-upload.jks` (prior key backed up at `/Users/umeshmc/.android/elsewhere-upload-bak.jks`), wired locally via gitignored `android/keystore.properties` (plus CI env vars supported in `android/app/build.gradle.kts`).
- **Play Console account:** **Mirai Seasons Group LLC** Organization account (Illinois LLC, D-U-N-S `152-582845`, owner **Vineetha Umesh** via `vineetha@miraiseasonsgroup.com` or `hello@miraiseasonsgroup.com`; public developer contact email `hello@miraiseasonsgroup.com`). **Not** a personal developer account.
- **Why `public/.well-known/assetlinks.json` changed & deployment timing:** The SHA-256 fingerprint was updated from the temporary earlier key (`7A:9F:...`) to Vineetha Umesh's Mirai Seasons Group LLC upload key (`52:F7:...`). It does **not** need to be deployed before uploading `app-release.aab` to Play Console or Internal Testing, **but** it **must** be deployed to `https://elsewheremusic.com/.well-known/assetlinks.json` (together with the Google Play App Signing key SHA-256 obtained from *Play Console -> Setup -> App signing* after enrolling) before rolling out to Production so Android App Links (`/t/*`, `/artist/*`, `/genre/*`) auto-verify cleanly.
- **Web endpoints & assets Android depends on (additions for the Cloudflare Workers port):**
  - **Remix data loaders (important if routing changes on Cloudflare):**
    - `GET /?_data=routes%2F_index` (home board stations, countries, genre counts)
    - `GET /artist/<id>?_data=routes%2Fartist.%24id` (artist poster page, notebook cards, related stations, photo metadata)
    - `GET /genre/<slug>?_data=routes%2Fgenre.%24slug` (24-hour Genre Sky stations, subgenres, Other skies)
  - **Exact Keeper & catalog query paths:** `GET /api/radio-catalog?stations=250`, `GET /api/radio-catalog?stations=8000&q=<query>`, `GET /api/station?uuid=<uuid>`, `GET /api/now-playing?url=<streamUrl>`, `POST /api/keeper/fact`, `POST /api/keeper/ask`.
  - **Static assets & App Link routes:** `/artists/<id>.jpg` (artist portraits), `/icons/artwork-512.png` (Cast fallback artwork), `/.well-known/assetlinks.json`, plus deep-link URL routes `/t/*`, `/artist/*`, and `/genre/*`. (Requests from Android send `User-Agent: ElsewhereAndroid/1.0` and `Accept: application/json`. Atlas country & language drilldowns hit Radio Browser mirrors directly and fall back to `/api/radio-catalog`.)
