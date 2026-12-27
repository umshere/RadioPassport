# Hour light for Elsewhere Android

## What the references contribute

| Reference | Observation and decision for the room |
|---|---|
| ElevenLabs | The open-source voice orb makes a small family of colours feel alive by changing their relationship. Take that soft internal movement, expand it beyond the edges of the screen and key it to playback state. A radio station needs neither a voice avatar nor microphone input. [ElevenLabs UI](https://elevenlabs.io/blog/elevenlabs-ui) |
| Apple Music and Apple Intelligence | Music carries album art into the player and supports artist-supplied motion. Siri places active light at the perimeter. Keep Elsewhere's photographic band as the artwork and let diffuse light enter from the sides, leaving the type and play seal in front. [Apple Music](https://artists.apple.com/support/5333-ios-17-whats-new) · [Apple Intelligence](https://www.apple.com/newsroom/2024/09/apple-intelligence-comes-to-iphone-ipad-and-mac-starting-next-month/) |
| Spotify, TIDAL and Pocket Casts | Spotify Canvas ties a loop to Now Playing and discourages rapid cuts. TIDAL's player keeps art, transport and queue distinct. Its public guide does not specify an algorithm for background colour. Pocket Casts explicitly derives its embedded player's background from show artwork. Elsewhere already has a reliable source of identity in the hour at a place, even when station artwork is missing. [Spotify Canvas](https://support.spotify.com/na-en/artists/article/canvas-guidelines/) · [TIDAL player](https://support.tidal.com/hc/en-us/articles/360004182777-Play-Queue) · [Pocket Casts player](https://support.pocketcasts.com/knowledge-base/embedding-the-pocket-casts-player-on-your-website/) |
| Arc and Linear | Arc carries a Space theme through surrounding chrome. Linear's redesign uses perceptual LCH and separate contrast controls for light and dark surfaces. Keep one field across navigation and give the Day room its own luminous pastels. [Arc Space themes](https://resources.arc.net/hc/en-us/articles/20498417809815-Arc-for-macOS-2022-Release-Notes) · [Linear design notes](https://linear.app/now/how-we-redesigned-the-linear-ui) |
| Stripe and Vercel | Stripe's mesh effect shows how broad, overlapping colour areas can carry a composition. The linked implementation is an independent reconstruction. Geist assigns distinct roles to page backgrounds, component surfaces and high-contrast fills. Borrow the scale of Stripe's field and preserve Elsewhere's existing surface hierarchy. [Stripe gradient reconstruction and demo](https://github.com/thelevicole/stripe-gradient) · [Geist colours](https://vercel.com/geist/colors) |
| Material 3 Expressive and Android 16 Pixel | Pixel's live wallpaper effects attach atmosphere to a scene and give the owner control. The Material refresh uses colour and motion to communicate state. Use Elsewhere's own hour tokens and motion preference. The same room must make sense as a still. [Pixel Drop](https://blog.google/intl/en-in/products/hardware/material-3-expressive-updates-in-the-latest-pixel-drop/) · [Pixel Live effects](https://support.google.com/pixelphone/answer/16517561?hl=en) |

## Six open-source Compose examples

| Example | What to borrow |
|---|---|
| [c5inco/Mesh](https://github.com/c5inco/Mesh) | The desktop editor makes positions and colour stops independently adjustable. Place the three centres deliberately and judge their still composition first. |
| [AndroidX animated mesh sample](https://developer.android.com/develop/ui/compose/graphics/draw/mesh-gradient#animate) | The sample remembers its painter and changes vertex positions in draw scope. Keep dimensions and rendering resources fixed while the centres move. |
| [Droidcon AGSL workshop, Animated Gradient](https://github.com/Kyriakos-Georgiopoulos/AGSL) | The completed gradient uses normalized coordinates and sine waves. A short-side-relative excursion gives similarly slow travel on a phone or unfolded screen. |
| [HypnoticCanvas, MeshGradient](https://github.com/mikepenz/HypnoticCanvas) | Its example exposes the colour field independently of the content modifier. Give Elsewhere a single background composable with explicit hour and playback inputs. |
| [Paper Shaders Android, mesh-gradient and static-mesh-gradient](https://github.com/AndreFrelicot/paper-shaders-android) | Compare the static and moving treatments. A paused field can retain the same identity. The render host's pixel budget is a reminder that fullscreen cost depends on resolution. |
| [Paper Shaders Android, grain-gradient](https://github.com/AndreFrelicot/paper-shaders-android/blob/main/README.md) | Separate the scale of grain from the scale of the colour field. Use fixed, one-pixel grain so a still room never sparkles. |

## Android constraints checked in this checkout

The catalog pins AGP 9.0.1, Kotlin 2.3.20, lifecycle 2.10.0 and Compose BOM 2026.03.01. The cached BOM POM resolves UI, UI Graphics and Animation to 1.10.6. Inspection of the corresponding Android AAR class lists found RadialGradient and Vertices in UI Graphics and no MeshGradientPainter in either UI or UI Graphics. The newer painter in the AndroidX sample cannot be imported here. Platform android.graphics.Mesh is a different API, introduced at 34. The app spans API 26–36 and already has lifecycle-runtime-compose. [Compose mesh API](https://developer.android.com/develop/ui/compose/graphics/draw/mesh-gradient) · [Platform Mesh](https://developer.android.com/reference/android/graphics/Mesh)

NightRoot currently paints ink, RoomBand, a screen-specific ink scrim, then the screens. RoomLightOverlay already animates the photographic plates and their hour tint. Desk has an additional translucent panel, and cards and sheets own their surfaces. Put the new field on the ink plane, before both plates. Resolve the same page or station bucket as the band. If neither exists, use the listener's civil hour for ambient light only.

Brush.radialGradient supplies a smooth falloff without sampling neighbouring screen pixels. A moving brush centre or a new draw size can rebuild its shader. Bake one white-to-transparent radial brush into a reusable 256 × 256 alpha mask (~64 KiB). Tint it at draw time and scale three bounded copies in one Canvas. This lets even an hour crossover reuse the mask, paint and destination rectangle. Read the clock and animated colours inside draw. A graphicsLayer can reuse recorded draw instructions during transforms, but independently compositing three large translucent layers adds work and a changing drawing still needs recording. [Compose brushes](https://developer.android.com/develop/ui/compose/graphics/draw/brush) · [Graphics modifiers and caching](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers) · [Overdraw](https://developer.android.com/topic/performance/rendering/overdraw)

Dark 8-bit ramps may show steps across many adjacent pixels. Use the ink fill itself as a stationary, repeating 64 × 64 pixel tile of ink varied by one sRGB code value in either direction. This breaks up uniform contours, adds no separate full-screen grain pass and gives playback and pause exactly the same texture. Request filtered mask sampling and paint dithering. Hardware and display processing still affect the result. [Android Paint](https://developer.android.com/reference/android/graphics/Paint)

## Palette and movement

These are sRGB hex endpoints, ordered left, right, lower left. The first two areas carry the hour, with the third settling into a cooler shadow. Day values stay close to paper in lightness. Use animateColorAsState for a 900 ms hour transition. Compose's colour vector converter interpolates in Oklab, which gives steadier perceived lightness than direct RGB interpolation. Normal alpha compositing still applies where the washes overlap. Keep lacquer exclusively on the transport. [Oklab](https://bottosson.github.io/posts/oklab/) · [Compose colour converter](https://raw.githubusercontent.com/androidx/androidx/androidx-main/compose/animation/animation/src/commonMain/kotlin/androidx/compose/animation/ColorVectorConverter.kt)

| Hour | Night room | Day room |
|---|---|---|
| Dawn | rose #A06C80 · amber #AA8152 · soft violet #867399 | #FFD9DF · #FAE5C0 · #EEE0FC |
| Midday | gold #A58250 · sky teal #60938C · blue haze #758D9C | #FFE5B5 · #CEEFE5 · #D6EBFA |
| Dusk | muted magenta #9D5C83 · ember #AB7452 · indigo #656894 | #FAD8E9 · #FFE1CC · #E4DFFF |
| Night | deep indigo #535C89 · teal #477E7D · violet #79658D | #DAE1FF · #D0EBE7 · #EDDEF6 |

Anchor centres at (10%, 28%), (84%, 48%) and (22%, 86%). Give each a radius of 62% of the short edge. Fade the mask to 32% strength halfway to its edge and zero at the rim. Peak opacity per wash is 0.20 in Night and 0.14 in Day. Soft tails overlap while the brightest centres stay apart. Use a 32-second elliptical orbit with fixed phase offsets, drifting at most 3.5% of the short edge horizontally and 2.5% vertically. Advance at 20 updates/s while live and visible. On pause hold the exact position. An hour change while paused moves colour only. Cut immediately to the new palette with reduced motion and suspend both clocks below lifecycle STARTED.

Check normal-sized bone and dust at 4.5:1 against a conservative wash of 0.23 Night or 0.18 Day on ink, including the adverse one-code grain value. This is a token-level guard. Photographic peaks, the settling band and overlying scrims require an actual screen check. [WCAG contrast calculation](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html)

## Performance targets and rejected options

API 26–32 and 33+ share the cached brush mask. Both keep a coloured still frame when paused. Budget one opaque base draw and three bounded blended draws, under 100 KiB of persistent texture pixels, no per-frame application drawing allocations, and zero scheduled aurora updates once paused and settled. Target less than 1 ms incremental p95 frame time and less than one percentage point additional missed frames during a 60-second Hall scroll/play comparison on a mid-range Galaxy A-series phone. At 60 Hz the whole frame has 16.7 ms, at 120 Hz only 8.3 ms. Compare identical brightness, refresh rate, station and temperature. Use FrameTimeline and GPU overdraw, then compare repeated ten-minute screen-on playback runs for power. These are acceptance targets, not measured Galaxy results. [Android slow rendering](https://developer.android.com/topic/performance/issues/render) · [GPU overdraw](https://developer.android.com/topic/performance/rendering/overdraw)

- **Full-window blur** requires an additional graphics layer and samples a large area. Compose blur is supported from API 31. Soft radial edges supply the intended falloff across the whole SDK range. [Compose graphics modifiers](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers)
- **Noise-warped AGSL on 33+** could perturb each pixel's sample coordinates with low-frequency noise. It would add a second renderer, different colour output and device-dependent fragment cost for a distortion mostly hidden by the plates. [Android Graphics Shading Language](https://developer.android.com/develop/ui/views/graphics/agsl)
- **Triangulated mesh, video or an audio-reactive orb** would introduce geometry maintenance, decoder work or audio coupling for a background whose only signal is the hour. Three locally rendered washes also work offline, with no asset download or dependency.

## Implementation checks

The Kotlin and Compose compiler compiled the app and test sources directly against the cached libraries. JUnit passed all 48 tests. At the conservative overlap budgets above, the lowest calculated dust contrast was 4.57:1 in Night and 4.58:1 in Day. Inspection of the compiled draw callback and its wash helper found no object-construction instructions.

The requested Gradle build stopped at its wrapper lock, including after the stop-and-retry procedure. With a writable Gradle home it reached service initialization, where the sandbox denied the file-lock service's local socket. APK assembly, final on-device appearance, frame timing and battery use remain unverified.
