# Handoff: Web UI Moments & Polish → Android Review

**Date:** 2026-12-25  
**From:** Elsewhere Web (`https://elsewheremusic.com`, `/Users/umeshmc/Code/ElsewhereMusic` on `main` at `650e8c3`)  
**To:** Elsewhere Android thread (`/Users/umeshmc/Code/RadioPassport/android`, branch `android/redesign`)  
**Purpose:** Document every UI moment, tactile micro-interaction, layout fix, and dismissal polish shipped live on Web today so Android can review and selectively port the best pieces into Jetpack Compose.

> **Workspace note:** `/Users/umeshmc/Code/RadioPassport` already has uncommitted Android edits (Desk Keeper redesign, CastController, LaunchShader, KeeperCommandPlanner). Review against current working tree before modifying any Kotlin files.

---

## 1. Web Commit Ledger (`fba8374` → `650e8c3`)

| Commit | Summary | Android Priority |
|---|---|---|
| `fba8374` | Core 7 UI Moments: Copy button, Like burst, Signal Return, Live Level Bars, 3D Flip Coin, Gliding Hour Rail/Subgenres, Paper Plane send, 4s Breath Orbs | High |
| `6117d9e` | Bright two-stop solar-hour signal gradients (Night & Day) + station-longitude solar-hour fix | High |
| `243feb7` | Unified Paper Plane send animation + red-to-gold gliding selection outlines across all tabs/chips | High |
| `3bd7158` | Inset card pick border fix, unified Hour Rail 1px red-to-gold frame, smooth 4-scene GPU aurora opacity crossfade (`2.4s`) | Medium |
| `c7d0a1b` | Settings sheet makeover (editorial icons + subtitles + Brass Rocker Switch) + minimal Keeper radial menu with Quiet/Speak up & hush badge | High (Settings) / Evaluate (Radial) |
| `09459d6` | Close button (`×`) + horizontal swipe-to-dismiss on `INKED` stamp toasts and every sudden floating card | High |
| `c181bfb` | Dismiss stale Keeper `"Land here"` / `"Board it"` bubble immediately when playback starts | Check parity |
| `650e8c3` | Ticket Sheet icon consistency (`CARD`, `STORY`, `QR`, `LIVE ROOM`, `COPY TICKET`, `COPY LINK`, `SAVE IMAGE`, `LISTEN TOGETHER`) + `360px` S9 single-row/zero-truncation layout | High |

---

## 2. Shared Design & Motion Tokens (Compose Translation)

Use these exact tokens so Web and Android feel like one tactile instrument:

### Spring & Timing
- **Playful snap spring (`--ew-spring`):** Web uses `cubic-bezier(.34, 1.48, .64, 1)` / CSS `linear(...)`.  
  Compose equivalent: `spring(dampingRatio = 0.56f, stiffness = 360f)` (for active tab glides, rocker thumb, radial petal fan-out, coin flip, plane nudge, heart pop).
- **Mechanical settle (`--ew-settle`):** fast ease-out, `tween(durationMillis = 180..240, easing = FastOutSlowInEasing)` for dismissals and micro-slides.
- **Aurora crossfade:** `tween(durationMillis = 2400, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` on pure layer `alpha` (never animate gradient stops directly).
- **Micro-Animation Handoff Timing (do NOT cover animations at `0ms`):** never open an in-app sheet/modal or navigate directly on top of a micro-animated trigger button before its takeoff/confirm beat reads.
  - Paper Plane takeoff before opening `ShareTicketSheet`: wait `~360ms` (out of a `560ms` flight cycle) before presenting the sheet.
  - Radial / action confirm pop (`hush`, `ask`, `desk`, `poke`): wait `~160ms` before closing or navigating.
  - Collapse ALL handoff waits to `0ms` when system animations are disabled (`ANIMATOR_DURATION_SCALE == 0`).
  - Keep OS-level `Intent.ACTION_CHOOSER` / `navigator.share()` calls synchronous inside the user tap so platforms never block the share sheet.
- **Reduced motion:** honour Android's `ValueAnimator.areAnimatorsEnabled()` / `Settings.Global.ANIMATOR_DURATION_SCALE` (or app reduced-motion preference) — drop springs/loops, keep crisp instant state changes.

### Red-to-Gold Active Glide (`--ew-glide-border` / `--ew-glide-fill`)
- **Border:** `Brush.linearGradient` at ~`125deg` from Lacquer (`#C73A3A` / `Color.Lacquer`) → Foil (`#D6B472` / `Color.Foil`), `1.dp` stroke.
- **Fill:** subtle translucent tint of Lacquer/Foil over dark leather/ink background.
- **Rule:** Same active treatment across EVERY segmented switcher, tab bar, chip group, active switch, and highlighted radial button.

### Bright Two-Stop Solar Hour Signal Gradients (from `app/styles/01-tokens-base.css`)
Always derive from the **station's own local solar hour** (never device-local clock). Stations without coordinates show neutral/unknown.

| Hour | Night Room (A → B) | Day Room (A → B) |
|---|---|---|
| **Dawn** | `#FF5CA8` → `#FFBD59` | `#C81D77` → `#D97706` |
| **Midday** | `#38E4C6` → `#FFE58F` | `#0E8A74` → `#1D63B8` |
| **Dusk** | `#FF5E62` → `#B46CFF` | `#D9481E` → `#7C3AED` |
| **Night** | `#68E0CF` → `#9D8CFF` | `#0F766E` → `#5B3FD1` |

### Hard Craft Rules
- **Square corners (`0.dp`)** on cards, buttons, tabs, badges, switches (except play disc, flip coin, and tiny status dots).
- **1.5–1.6dp stroke square-miter vector glyphs** (`StrokeCap.Square`, `StrokeJoin.Miter`).
- **Voice / banned words:** never use `discover`, `seamless`, `AI-powered`, `widget`, `playlist`, `unlock`, `explore`. Keep micro-copy dry, warm, and passport-flavored.

---

## 3. Feature-by-Feature Catalog & Android Adoption Matrix

### A. Ticket Sheet Icons & 360dp S9 Layout — **ADOPT (High Priority)**
- **Web reference:** `app/components/share/RoomIcons.tsx`, `app/components/share/TicketSheet.tsx`, `app/styles/12-share.css` (`650e8c3`)
- **What Web fixed:**
  - All 4 shape tabs (`CARD`, `STORY`, `QR`, `LIVE ROOM`) stay on **one equal-width horizontal row** (`flex-wrap: nowrap`) — no orphan wrapped tab.
  - Added square-miter icons to **every** tab & action:
    - `CARD` → `CardFrameIcon` (horizontal postcard)
    - `STORY` → `StoryFrameIcon` (vertical 4:5 frame)
    - `QR` → `QrStampIcon`
    - `LIVE ROOM` → `SignalTableIcon` (with 4s live breath ring when room is active)
    - `COPY TICKET` → `CardFrameIcon` + morphing check (`Copied`)
    - `COPY LINK` → `LinkChainIcon` + morphing check (`Copied`)
    - `SAVE IMAGE` → `SaveDownloadIcon` + morphing check (`Saved`)
    - `LISTEN TOGETHER — open a live line` → `SignalTableIcon`
  - On narrow phones (`≤ 520px`, verified at **`360×740`** S9 width), tabs and the 3-up secondary row stack **icon above label** with equal height (`52dp` tabs / `56dp` actions) and smaller uppercase mono tracking (`9–9.5sp`), eliminating `COPY...` truncation completely.
- **Android targets:** `ui/night/desk/ShareTicketSheet.kt`, `ui/night/desk/RoomIcons.kt`
- **Verify:** Render `ShareTicketSheet` at `360.dp` width — confirm single-row equal-width tabs, zero ellipsis/clipping on any button, distinct icon per action.

### B. Swipe-to-Dismiss + Close (`×`) on All Sudden Popovers & Stamp Toasts — **ADOPT (High Priority)**
- **Web reference:** `app/hooks/useSwipeDismiss.ts`, `app/components/radio-passport/ToastChannel.tsx`, `app/components/share/TuneBridge.tsx`, `app/components/share/ListenRoomBar.tsx`, `app/components/radio-passport/TrailWhisper.tsx`, `app/styles/05-dock.css`, `app/styles/09-button-states.css` (`09459d6`)
- **Exact gesture spec:**
  - Horizontal drag tracks 1:1 with finger (`translationX` + fading `alpha = max(0.28f, 1f - abs(dx) / 240dp)`).
  - Dismiss if **`abs(dx) >= max(56.dp, min(96.dp, width * 0.28f))`** OR quick flick **`abs(dx) >= 24.dp && velocity >= 420.dp/s`**.
  - On dismiss: slide out to `±115%` width + `alpha = 0` (`180ms` settle, or instant when reduced motion).
  - On early release: spring back to `0` (`dampingRatio = 0.56f, stiffness = 360f`).
  - Vertical scroll still wins (`abs(dy) > 12dp` cancels horizontal lock).
  - Every sudden floating card **always** carries an explicit top-right `×` close button (`40–44.dp` touch target, right padding so text never overlaps it).
- **Android targets:** `INKED` stamp toast / notices in `NightRoot.kt` & `InkStamp.kt`, incoming friend / return ticket card (`ReturnTicket.kt`), `ListenRoomBar.kt` arrival & QR pass popover, any Keeper floating bubble.
- **Tip:** Compose `SwipeToDismissBox` or a small reusable `Modifier.swipeToDismissCard(onDismiss)` with `pointerInput` + `VelocityTracker` keeps the exact distance+flick feel and won't swallow child button clicks.

### C. Settings Makeover — Editorial Icons + Tactile Brass Rocker Switch + 3D Flip Coin — **ADOPT (High Priority)**
- **Web reference:** `app/components/settings/SettingsIcons.tsx`, `app/components/settings/SettingsSheet.tsx`, `app/styles/22-settings.css` (`fba8374`, `c7d0a1b`)
- **What changed:**
  - Header: `34×34` square foil-bordered dial badge beside serif `Settings` title + mono `For this browser.` subtitle.
  - Every toggle row: leading `34×34` square icon tile (lights up red-to-gold when active) + title + **concise 1-line subtitle** explaining the live state (e.g., *Quiet Keeper*: `"Hushed — tap the Keeper anytime to speak up"` / `"Speaks up as you tune and wander"`).
  - **Tactile Brass Rocker Switch**: `64×36` square housing, etched `I` / `0` track marks, square brass thumb sliding on `--ew-spring`, subtle horizontal squash/stretch (`scaleX(1.16)`) while pressed, red-to-gold active border & fill.
  - **3D Flip Coin** (if Day/Night theme is exposed on Android): `graphicsLayer { rotationY = flipAngle; cameraDistance = 12f * density }` swapping moon ↔ sun on spring.
  - **Links (`How it works`, `Send a friend a ticket`, `Show me around`, etc.):** fixed leading `34×34` square icon slot, bright bone label, subtle trailing arrow / launching `PaperPlane` glyph.
- **Android target:** `ui/night/passport/SettingsSheet.kt` (adapt copy for Android — e.g., `"For this phone."` / existing Android settings toggles).

### D. Bright Hour-Gradient Signal Moments — **ADOPT (High Priority)**
- **Web reference:** `app/styles/01-tokens-base.css`, `app/styles/05-dock.css`, `app/components/PlayerDock.tsx`, `app/components/ui/LiveLevelBars.tsx`, `app/components/share/RoomIcons.tsx` (`fba8374`, `6117d9e`)
- **3 signature moments (all colored by the station's local solar hour gradient):**
  1. **Signal Return (buffering trace):** thin `2.dp` horizontal oscilloscope pulse sweeping along the top edge of the MiniPlayer while `SignalState.BUFFERING`, fading out cleanly once `LIVE`.
  2. **4s Breath Orb:** tiny square/dot pulsing gently (`4s ease-in-out`) beside `LIVE · <CITY>` in the MiniPlayer and on live room icons.
  3. **Live Level Bars:** 4 thin vertical bars dancing inside the active playing row / play square (Home, Genre, Artist lists). Stop/freeze under reduced motion.
- **Important check:** Verify Android's `MiniPlayer.kt`, `ArtistPage.kt`, and `GenrePage.kt` compute the hour from the **station's coordinates/longitude**, never `LocalTime.now()` on the user's phone!

### E. Unified Micro-Interaction Grammar — **ADOPT (High Priority)**
- **Web reference:** `app/components/ui/PaperPlaneGlyph.tsx`, `app/components/ui/LikeBurstGlyph.tsx`, `app/components/ui/CopyMomentButton.tsx`, `app/styles/09-button-states.css` (`fba8374`, `243feb7`, `3bd7158`)
- **4 reusable Compose primitives (in `ui/components/ElsewherePrimitives.kt`):**
  1. **`PaperPlaneGlyph` + send pulse:** slight pull-back (`-3dp, +3dp`) → diagonal launch (`+16dp, -16dp`, fade out) → reset in (`740ms`). Use on Share, Send ticket, and Keeper Ask buttons.
  2. **`LikeBurstGlyph`:** heart squash/rebound (`1 → 0.76 → 1.24 → 0.96 → 1`) + expanding lacquer ring + brass reticle rays when keeping/saving a station.
  3. **`CopyMomentButton`:** icon morphs into drawn checkmark (`PathMeasure` / trim) while label rolls upward to `"Copied"` / `"Saved"` (`2s` hold, never disables button).
  4. **Gliding red-to-gold active indicator:** animated `offsetX` / `width` border+fill rectangle gliding between chips/tabs (`PlaceHourShortcuts.kt`, `GenrePage.kt` subgenres, `AtlasScreen.kt`, `ShareTicketSheet.kt` shapes, sleep timer chips). Note: remember the earlier Android feedback — ensure the active indicator snaps cleanly on config/window-width changes (Foldables!).

### F. Smooth GPU Aurora Crossfade — **MEDIUM / CHECK EXISTING**
- **Web reference:** `app/components/env/EnvLayer.tsx`, `app/styles/21-aurora.css` (`3bd7158`)
- **What Web fixed:** Animating gradient color stops directly caused violent snapping between solar hours. Replacing that with **4 pre-baked hour scenes** (`dawn`, `midday`, `dusk`, `night`) crossfaded strictly via GPU `alpha` over `2.4s` eliminated all flashing.
- **Android target:** `ui/components/AuroraBackdrop.kt` — inspect whether hour switches currently lerp hex stops directly; if any flash/muddy mid-hue appears, swap to stacked pre-colored layers crossfaded via `animateFloatAsState` `alpha`.

### G. Minimal Keeper Radial Menu + Hush Badge — **EVALUATE FOR ANDROID**
- **Web reference:** `app/components/keeper/KeeperRadialMenu.tsx`, `app/components/keeper/KeeperFloat.tsx`, `app/styles/10-keeper.css` (`c7d0a1b`)
- **What Web built:**
  - Tapping the Keeper (active **or** hushed) rotates a subtle square brass frame and fans 4 compact `36×36` square action tiles (`Quiet / Speak up`, `Ask`, `Ticket`, `Desk`) on a staggered spring arc (`38ms` stagger).
  - Hushed state shows a small top-right mute badge (red-to-gold border) and calms the sprite opacity/saturation; tapping a hushed Keeper opens the menu with **`Speak up`** highlighted so waking him is 1 tap.
  - On narrow phones (`390×844`), the floating Keeper **hops inward/upward** `(-26dp, -38dp)` when open and fans on explicit angles `[-76°, -124°, -172°, -212°]` (`r = 92dp`) so every tile has **0dp overlap** with each other, the Keeper, the bottom dock, and screen edges.
- **Android decision:** Because Android is currently redesigning the Desk Keeper card (`KeeperNotes.kt` / `DeskScreen.kt`), evaluate whether this radial menu fits a **floating Keeper button** (great for quick 1-tap hush/share without opening a sheet) or whether keeping Quiet/Ask/Ticket inside the redesigned Desk Keeper sheet is cleaner. Avoid duplicating controls in both places unnecessarily.

### H. Stale Keeper Prompt Dismissal on Tune — **CHECK PARITY**
- **Web reference:** `app/hooks/home/useHomeGuide.ts`, `app/pages/HomeRedesign.tsx` (`c181bfb`)
- **Bug fixed:** Clicking `"Land here"` or `"Board it"` inside the Keeper's prompt left the prompt bubble sitting there even after playback started. Now both the button handler and the `isPlaying` watcher immediately clear the prompt and switch the Keeper to `listening`.
- **Android targets:** `ElsewhereViewModel.kt`, `KeeperNotes.kt` — verify no onboarding/prompt card stays stuck on `"Land here"` / `"Board it"` after the user starts playback from anywhere.

### I. Web-Only / Skip on Android
- **CSS `anchor-name` / `position-anchor`:** Compose handles sliding tab indicators natively via `animateDpAsState` + `onGloballyPositioned` / `TabRow` indicator.
- **`KeeperRoam` desktop document-scroll walking:** Desktop-only (`>= 961px`). Android uses the Desk Keeper card and compact navigation surfaces.
- **Inset CSS `outline-offset` scroll-edge clip fix (`3bd7158`):** Compose `LazyRow` with `contentPadding` doesn't hit CSS `overflow-x` outline clipping.

---

## 4. Suggested Phased Adoption Order for Android

1. **Phase 1 — High-Impact Consistency (lowest risk, fastest win)**
   - **A.** `ShareTicketSheet.kt` + `RoomIcons.kt`: single-row 4 tabs with icons, 3-up bottom row icon-above-label at `360.dp`, distinct icons, `Saved` confirmation.
   - **B.** Swipe-to-dismiss + `×` close button on `INKED` stamp popovers, return/friend ticket cards, room arrival & QR popovers.
   - **H.** Quick check that tuning clears any stale `"Land here"` / `"Board it"` Keeper prompt.
2. **Phase 2 — Signature Tactile Identity**
   - **D.** Bright station-solar-hour Signal Return trace (buffering), 4s Breath Orb, and 4 Live Level Bars on active rows.
   - **E.** Shared Compose primitives: `PaperPlaneGlyph`, `LikeBurstGlyph`, `CopyMomentButton`, and red-to-gold gliding tab indicator.
   - **C.** `SettingsSheet.kt` editorial icons + 1-line helper subtitles + tactile Brass Rocker Switch (`I`/`0` marks, spring thumb).
3. **Phase 3 — Polish & Evaluation**
   - **F.** Audit `AuroraBackdrop.kt` hour transitions; switch to 4 pre-baked `alpha`-crossfaded scenes if any snap/muddy mid-blend occurs.
   - **G.** Decide on Keeper radial menu vs. inline Quiet/Ask/Ticket inside the redesigned Desk Keeper card.

---

## 5. Verification Checklist for Android PRs
- Render Compose Previews at **`360×740` (Samsung S9)** and unfolded width for `ShareTicketSheet`, `SettingsSheet`, and any new floating/radial card — zero text ellipsis (`COPY...`), zero wrapped tab bars, zero dock overlap.
- Test with **Android Animations disabled** (`ANIMATOR_DURATION_SCALE = 0`) — all toggles, dismissals, and states stay crisp and instant.
- Verify **solar-hour signal colors** change based on the **station's local hour**, not the device clock.
- Check accessibility: explicit `contentDescription` on icon buttons, `48.dp` min touch targets (or `44.dp` visual + padding), `Role.Switch` on Brass Rocker Switches.
- Run `./gradlew testDebugUnitTest assembleDebug` after each phase.
