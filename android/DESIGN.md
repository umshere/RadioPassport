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
