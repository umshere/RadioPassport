# Handoff: Local sounds sleeves & Genre masthead sleeve (2026-12-26)

## Uncommitted additions in `/Users/umeshmc/Code/RadioPassport/android/`

- **28 drawables:** `android/app/src/main/res/drawable-nodpi/local_*.webp` (`512×512` WebP, mirroring web `public/local-sound-covers/`).
- **New registry:** `android/app/src/main/kotlin/com/elsewheremusic/app/ui/art/LocalSoundSleeveArt.kt` (`LOCAL_SOUND_COVER_IDS`, `LOCAL_SOUND_DRAWABLE_IDS`, `LOCAL_SOUND_SISTER_MAP`, `localSoundCoverId`, `localSoundDrawableRes`).
- **Updated `GenreDetailOverlay`:** `android/app/src/main/kotlin/com/elsewheremusic/app/ui/screens/ArtistGenreOverlays.kt` (`L1170–L1200`) now renders the `84.dp` vinyl sleeve beside the serif title alongside **`OTHER SKIES`**.
- **Checks run:** `assembleDebug` **passed**; **208/209** unit tests passed (1 pre-existing unrelated failure: `ElsewhereModelsTest.kt:293`, `ARTIST_CHIPS.size >= 45`).

## Remaining parity work for Android

- Add `HomeLocalSounds` shelf + dedicated `LocalSoundDetailOverlay` using `localSoundDrawableRes(id)`, exact-tag search (never widening to a broad language like `hindi`), no misleading board-sample `N live` count, and an **`OTHER LOCAL SOUNDS`** switcher.
- Commit, verify on S9, bump version, and ship via `elsewhere-android-release`.
