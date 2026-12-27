# Elsewhere Android: design rules

The look is a night-time passport: leather, gold foil, red lacquer, paper stamps. These rules win over any general Compose or Material skill.

Sources: `ui/theme/` (values in code), the "Elsewhere" design system (https://claude.ai/artifact/KKCEZDJp8YyEuvQhSjaJEg) and the redesign canvas (https://claude.ai/artifact/FCknFkdaH1FRqzqyYnUtRm, not yet built). Web rules are in `docs/DESIGN_SPECS.md`.

## Colour

Use `LocalElsewhereColors.current`. No hex values in screens; add a token in `ui/theme/Color.kt` first.

| Token | Use |
|---|---|
| `ink`, `leather`, `hide` | Background and raised surfaces |
| `bone`, `dust` | Main and secondary text |
| `lacquer` | Fill only, one red object per view (the play seal) |
| `lacquerText` | Red text |
| `foil`, `foilLine` | Gold accents and borders |
| `ether` | Live signal only |
| `hourDawn` / `Midday` / `Dusk` / `Night` | The hour at the place, never decoration |
| `passportPaper`, `passportInk0..2` | Passport pages and stamps |

Day and night both have to work. Never use wallpaper (dynamic) colour.

## Type

- **Newsreader italic** (`headline*`, `displaySmall`): the human voice, place names, the Keeper.
- **Schibsted Grotesk** (`title*`, `body*`): interface.
- **Azeret Mono**, uppercase and tracked (`label*`): clocks, codes, signal facts.
- Nothing below 11sp in new work. `labelMedium` and `labelSmall` are 10sp today; raise them when those screens are rebuilt.

## Shape and depth

- Square corners. 2dp only on chips, art and stamps.
- Depth comes from the band background, the hour tint, thin foil lines and paper grain, not from rounded cards and shadows.

## Pictures

- The band (`env_band_near`, `env_band_far`) is the living background. It moves only while audio is live.
- Draw the sky (sun, moon, skyline). No stock city photos.
- Real flags. The Elsewhere mark or a station plate when art is missing.
- The Keeper is a pixel character; do not restyle or upscale him with smoothing.

## Generative sleeves

The sixteen genre sleeves are individual, original image-generated vintage record-jacket scenes. Their per-genre prompts and the two-round contact-sheet review live in `tools/covers/art/`; the full-resolution source images are ignored under `src-NOT-COMMITTED/`. The old deterministic Pillow press and its WebPs remain in `tools/covers/` and `tools/covers/legacy/` as a fallback reference. Runtime code maps each genre slug to its `drawable-nodpi` WebP, remembers the direct resource ID by slug and paints one static image; the previous Canvas remains the fallback if an asset is absent.

### Rendering choice

- The original images are resized and lightly sharpened to 512px, then optimized to WebP by `tools/covers/art/assemble_covers.py`; Compose draws one resource image with no animated or per-frame art work.
- The image sources and assembly tooling stay out of the APK and scroll path. Keep each cover at 30–60 KB and the set below 1 MB.
- Rebuild optimized WebPs and the labelled contact sheet with `python3 android/tools/covers/art/assemble_covers.py`. `tools/covers/generate_covers.py` and `tools/covers/test_generate_covers.py` still describe and validate the legacy deterministic artwork.

### Adding a sleeve

1. Add the genre slug to `GENRE_SLUGS` and its existing `SleeveKind` mapping in `ElsewhereModels.kt`; preserve every current route and count path.
2. Write a unique scene and composition prompt for the genre in `tools/covers/art/prompts.md`; do not reuse a template with swapped colors. Keep every cover free of text and marks.
3. Render and view the full labelled 4×4 contact sheet, update its review, and inspect the tile at phone size. Asset files use `genre_<slug>.webp`; Android resource names cannot contain hyphens, so `hiphop-rnb` becomes `genre_hiphop_rnb.webp` through `ui/art/GenreSleeveArt.kt`.
4. Keep the image 512px square, each WebP between 30 and 60 KB and the set below 1 MB. Keep slug-to-asset completeness and the existing fallback.

### Press rules

- Palette: `ink` `#0C0B09`, `bone`, gold, teal, ember, lacquer red, honey, violet, wine, moss, sand, plum, umber and pink. Use lacquer red as one intentional print plate, not a background wash across the collection.
- Build with hard geometry, cropped oversized forms, analog grain, halftone dots, deliberate registration shifts, moiré and measured grids. Let contrast and negative space survive a small tile.
- Never print live counts, station names, genre titles, invented facts or generic centered genre icons inside generated art. Genre name and station count captions belong in Compose beside the sleeve.
- Anti-slop review: scan all sixteen together for repeated silhouettes, identical layout templates, centered symbols, muddy contrast, invisible texture, clipped type, default iconography and art that collapses at phone size. Revise any repeated visual read before shipping.

## Motion

- Easing `CubicBezierEasing(0.22f, 1f, 0.36f, 1f)`. About 180ms for presses; screen changes follow the canvas motion plan (`docs/ideas/app-redesign-motion-plan.html`).
- Every gesture has a visible button that does the same thing.
- When system animations are off, cut instead of animating.
- Read fast-changing values in `graphicsLayer` or draw, not in composition. Release builds must stay smooth on a mid-range phone.

## Truth

- Never invent a song title, a count or a fact. Say "This station hasn't sent a title".
- No autoplay without a user action. No streaks, points or scores. Never charge to hear radio.

## Anti-slop check

Any "yes" is a finding. Items marked * were taken from [NI3singh/android-compose-design-skill](https://github.com/NI3singh/android-compose-design-skill) (MIT).

1. Stock Material look: pill navigation indicator, rounded `Card` stack, purple or wallpaper colour, default FAB, stock glyphs as the only visual language?
2. Every block the same weight, with no single thing the screen is for?
3. Red on more than one object, or gold or `ether` used as filler?
4. Icon in a coloured circle standing in for real art, a flag or a plate?
5. Placeholder or invented content?
6. More than one control doing the same job, or an explanation the layout should make unnecessary?
7. Text below 11sp, touch target below 48dp, contrast below 4.5:1, a gesture with no button, or a layout that breaks with large system font*?
8. Motion that does not show where something came from or what state it is in, or many small twitches competing with the screen's one moment*?
9. Would the screen look the same in any other radio app?
10. *Flat and dead: one solid background, `ink`, `leather` and `hide` not used as separate layers, no light or texture?
11. *One long run of identical rows or cards with one gap everywhere, with no change of pace between sections?
12. *Titles, data and body so close in size and weight that rank is not readable at a glance?
13. *Changing numbers that shift as they tick? Use Azeret Mono or tabular figures.
14. *Loading, empty, offline, failed-stream or first-run state left plain or missing?

## Standing rules for every screen and page

- **Mini player:** every screen except the Desk shows the mini player (previous, play or pause, next) while a station is loaded. Pages opened from the Atlas (Sound, Artist, Country) and the Passport pages are not exceptions. A new page must be checked for this before it ships.
- **Back:** every page supports the system back swipe and returns to the screen it came from.
- **Quiet by default:** keep the soul in one or two spots per screen; drop labels that only restate what is on screen; secondary actions are text links, not outlined buttons.
