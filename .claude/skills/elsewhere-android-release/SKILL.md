---
name: elsewhere-android-release
description: >
  Release the Elsewhere Android app (com.elsewheremusic.app) to Google Play:
  version bump, keyless CLI upload, track status, production promotion and
  review state. Use when the user says release the app, upload to Play, ship
  Android, is it in review, or /elsewhere-android-release.
---

**The Android app is not on `main`.** Code and `android/RELEASE.md` are on branch `android/native-app`: check it out (or use a worktree) before running anything below. To only read the guide:

```bash
git fetch origin android/native-app && git show origin/android/native-app:android/RELEASE.md
```

Do not merge that branch into `main`; its web files are older. Web deploys are a different skill (`elsewhere-deploy`).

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

4. `releaseStatus` is `DRAFT`, so publish the draft in Play Console (Internal testing > Edit release > Save and publish). Switching to `COMPLETED` is an option once the app is approved.
5. Production needs the owner's yes each time: `./gradlew promoteArtifact --from-track internal --promote-track production`, or Promote release in the console.

## Checking state

- Review status is only in Play Console > Publishing overview. The API reports a production release as `completed` even while it is still in review.
- Managed publishing is off: an approved release goes public on its own.
- Never print or commit tokens, keystores or `keystore.properties`. There is no JSON key (org policy blocks it).
- If the login fails, rerun the one-time login in `android/RELEASE.md`. That sign-in is the owner's to complete.

## Console only

App content declarations (such as foreground service) and country selection are done in Play Console. The `developer@` account is signed in on the second Chrome connected to Claude ("Browser 2"): `list_connected_browsers`, then `select_browser`.
