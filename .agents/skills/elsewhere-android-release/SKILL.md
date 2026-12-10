---
name: elsewhere-android-release
description: >
  Release the Elsewhere Android app (com.elsewheremusic.app) to Google Play:
  version bump, keyless CLI upload, track status, production promotion and
  review state. Use when the user says release the app, upload to Play, ship
  Android, is it in review, or /elsewhere-android-release.
---

Full facts are in `android/RELEASE.md`. The released code is on branch `android/v1.1` (redesign work on `android/redesign`); confirm the branch before a release. Web deploys are a different skill (`elsewhere-deploy`).

## Service account first

Use the CLI and the impersonated publisher service account for everything the API can do. Open the browser only for the rows marked Console. Do not click through the Console for something the CLI can do.

| Task | How |
|---|---|
| Upload a build, release notes | CLI |
| Publish a draft to Internal testing | CLI first (step 4) |
| Promote to production (owner's yes each time) | CLI |
| Store listing text and images | CLI (Gradle Play Publisher) |
| Add testers by single email | Console. The API only takes Google Groups |
| Review status | Console |
| App content declarations, countries | Console |

If the API refuses for lack of permission, say which permission is missing. Granting it is the owner's action.

## Accounts

- Play Console: `developer@miraiseasonsgroup.com`.
- Google Cloud and the CLI login: `hello@miraiseasonsgroup.com`. It is not stale, and `developer@` cannot open the Cloud project.
- Details in the accounts table in `android/RELEASE.md`.

## Every release

1. Bump `versionCode` and `versionName` in `android/app/build.gradle.kts`.
2. Update `android/app/src/main/play/release-notes/en-US/default.txt` (500 characters max). Users see it.
3. Upload to Internal testing:

```bash
export CLOUDSDK_CONFIG=$HOME/.config/gcloud-elsewhere GOOGLE_APPLICATION_CREDENTIALS=$HOME/.config/gcloud-elsewhere/application_default_credentials.json
cd android && JAVA_HOME=/Users/umeshmc/.local/jdk-17/Contents/Home ./gradlew testDebugUnitTest publishReleaseBundle --no-daemon
```

4. `releaseStatus` is now `COMPLETED` (changed 2026-12-10, app approved), so step 3 publishes to Internal testing by itself: **one command, no Console**. If Play ever refuses, stage with `DRAFT` and either run `./gradlew promoteArtifact --update internal --release-status completed` or publish in the Console (below). Before 2026-12-10 it was `DRAFT` and every release needed a Console click (1.2.0 (8) was done that way).
5. Production needs the owner's yes each time: `./gradlew promoteArtifact --from-track internal --promote-track production`, or Promote release in the console.

## Checking state

```bash
python3 android/play-check.py
```

Shows each track's release, then crash and ANR issues. Read only.

- Releases by track: works (checked 2026-12-08).
- Crash and ANR issues: refused with 403 until the Google Play Developer Reporting API is enabled in Cloud project `873660545953`. The owner enables it, signed in as `hello@` (state on 2026-12-08).
- Private install link, no release: `python3 android/play-check.py share FILE.aab`. Refused with `TOS_NOT_ACCEPTED` on 2026-12-08 until the owner accepts the Internal app sharing terms in Play Console as `developer@`. A shared build replaces the installed app on that phone. It uploads a build, so ask the owner first.
- Anything that reaches users (review replies, rollouts, listing changes) needs the owner's yes.
- Review status is only in Play Console > Publishing overview. The API reports a production release as `completed` even while it is still in review.
- Managed publishing is off: an approved release goes public on its own.
- Never print or commit tokens, keystores or `keystore.properties`. There is no JSON key (org policy blocks it).
- If the login fails, rerun the one-time login in `android/RELEASE.md`. That sign-in is the owner's to complete.

## Using the Console

`developer@` is signed in on **Browser 1** (not Browser 2, which has other Google accounts) as Google account index 3. Always use this URL form, because `/u/0/` lands on the "create developer account" page and must not be completed:

`https://play.google.com/console/u/3/developers/6371021912164004314/app/4976210409344652220/tracks/internal-testing`

`list_connected_browsers`, `select_browser` Browser 1, then navigate. Draft publish path: Edit release > Next > Save and publish > confirm. The only warning is the usual missing debug symbols, which is harmless. Check the sign-in state again if this fails; it moves.
