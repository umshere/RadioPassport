# Handoff: Local sounds sleeves & `/sound/$id` pages (2026-12-26)

## Commits on `main` (`/Users/umeshmc/Code/ElsewhereMusic`)

- **`741b4e6`** *(live on `elsewheremusic.com`, CF Workers `f07ca008-2827-4cb9-96cb-41afbbae2d6b`)*
  - Added 28 bespoke `512×512` WebP sleeves in `public/local-sound-covers/` (`1.36 MB`).
  - Added sister mapping registry `app/data/localSoundCovers.ts` (covers all non-generic traditions in `REGIONAL_TRADITIONS`).
  - Styled Home `Local sounds` shelf to match `By sound` (`app/styles/14-home.css`).
- **`136bba6`** *(live on `elsewheremusic.com`)*
  - Removed misleading board-sample `N LIVE` count from `HomeLocalSounds`.
  - Replaced `submitIntent(label)` with exact label search so traditions never widen to broad languages (e.g., *Bollywood* → `hindi`).
- **`dde3687`** *(live on `elsewheremusic.com`, CF Workers `23230540-eb93-40ae-ab27-94210883061a`)*
  - Added square custom vinyl sleeve artwork beside the serif title in `/genre/$slug` (`app/components/genre/GenreSky.tsx`, `app/styles/17-genre.css`).
  - Added dedicated `/sound/$id` route (`app/routes/sound.$id.tsx` + `app/services/genre/soundPage.server.ts`) reusing `GenreSkyView` with **exact-tag** live search (`tagExact=true`), real station count, custom `/local-sound-covers/<id>.webp` sleeve, and **`Other local sounds`** collapsible sleeve switcher.
  - Updated `HomeLocalSounds.tsx` to `<Link to="/sound/${sound.id}" prefetch="intent">` with `switcher` support; simplified `HomeRedesign.tsx` to `<HomeLocalSounds sounds={localSounds} />`.
  - Updated `tests/unit/genrePage.test.ts` and `tests/unit/homeModernAndLocalSounds.test.ts` (35/35 passed, `eslint` clean).
  - Deployed from a clean temporary worktree at `dde3687` so parallel uncommitted edits were not shipped.
  - Verified live `HTTP/2 200`: `/`, `/genre/country`, `/sound/bollywood`, `/sound/campursari`.

## Action for Web review/bug-fix thread

1. Do **not** revert or overwrite `741b4e6`, `136bba6`, or `dde3687` (all three are pushed to `origin/main` and **live**).
2. Finish your uncommitted fixes and verify:
   ```bash
   npm test && npm run typecheck && npm run lint && npm run build
   ```
3. Run `npm run ship` when your review fixes are ready.

# Android part

## Additions in `android/` (committed `a295f1e`, merged to `main`)

- **28 drawables:** `android/app/src/main/res/drawable-nodpi/local_*.webp` (`512×512` WebP, mirroring web `public/local-sound-covers/`).
- **New registry:** `android/app/src/main/kotlin/com/elsewheremusic/app/ui/art/LocalSoundSleeveArt.kt` (`LOCAL_SOUND_COVER_IDS`, `LOCAL_SOUND_DRAWABLE_IDS`, `LOCAL_SOUND_SISTER_MAP`, `localSoundCoverId`, `localSoundDrawableRes`).
- **Updated `GenreDetailOverlay`:** `android/app/src/main/kotlin/com/elsewheremusic/app/ui/screens/ArtistGenreOverlays.kt` (`L1170–L1200`) now renders the `84.dp` vinyl sleeve beside the serif title alongside **`OTHER SKIES`**.
- **Checks run:** `assembleDebug` **passed**; **208/209** unit tests passed (1 pre-existing unrelated failure: `ElsewhereModelsTest.kt:293`, `ARTIST_CHIPS.size >= 45`).

## Remaining parity work for Android

- Add `HomeLocalSounds` shelf + dedicated `LocalSoundDetailOverlay` using `localSoundDrawableRes(id)`, exact-tag search (never widening to a broad language like `hindi`), no misleading board-sample `N live` count, and an **`OTHER LOCAL SOUNDS`** switcher.
- Commit, verify on S9, bump version, and ship via `elsewhere-android-release`.
