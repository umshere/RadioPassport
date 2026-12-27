# Ideas

Discussed 2026-12-08. These are ideas, not commitments. What ships is in [FEATURES.md](./FEATURES.md) and [ROADMAP.md](./ROADMAP.md).

## Dated

**Follow midnight around the world** (New Year's Eve, 31 December). As midnight reaches each place, tap and hear that city's radio live. Website first, so a shared link needs no install. Needs correct time zones, stations tested shortly before, and a backup station per city. Do not promise a countdown. Not started.

## App redesign

Canvas with a tappable prototype, 11 still screens and a motion plan: https://claude.ai/artifact/FCknFkdaH1FRqzqyYnUtRm (private). Direction by Astra ([notes](./ideas/astra-design-direction.md)), screens by Opus 5.5. A copy of the motion plan source is in `ideas/app-redesign-motion-plan.html`.

Owner's first reaction: "looks good i guess". Not built. Suggested releases:

| Release | Contents |
|---|---|
| 1.2 | Tabs Hall, Atlas, Passport; rows with flags and local clocks; station card; mini player and Desk |
| 1.3 | Place cards, drawn skies, hour tint, living band background |
| 1.4 | New Atlas: places, sounds, artists |
| 1.5 | Long press, drag to dismiss, mini player growing into the Desk |
| 1.6 | Passport stamp ledger, one settings sheet |

## App improvements

- Correct local time (today it is estimated from longitude).
- Shared links show the station and wait for "Listen live".
- Kept stations on the home screen.
- No notification prompt at first launch.
- Share the ticket picture with the link.
- One settings place: day, night or follow phone; quiet Keeper; data saver later.
- No accounts for now. Later, a "Take my Passport" file to move stations and stamps.
- Place-and-hour shortcut, such as "Breakfast in Kochi".
- Later: Android Auto, data saver.
- Dropped: wake-up alarm, quick settings tile, stamp haptic as a separate feature. Widget can wait.

Detail: [feature review](./ideas/astra-features.md), [open question](./ideas/astra-open-question.md).

## Beyond the app

- **Station finder as CLI, API and MCP.** Ask for trance, get several live stations with city and listen links. Audio stays with the broadcaster.
- **Plugin for ChatGPT, Claude and others** (MCP Apps) with a small player card. Unknown: whether a live stream plays reliably in the sandbox. The card must declare its audio domains, so start with a hand-picked set. A public listing needs a verified publisher account, which is the owner's decision.
- **No 30-second recordings.** Free to listen is not free to copy. Alternative: "Listen for 30 seconds", live, then stop.

## Data and discovery

- A small shared vocabulary (genres, moods, languages, places, spellings) read by web, Android and any plugin.
- **Where else is this sound?** Jump between countries that list the same tag, and say why.
- **Follow a language** through places that list two languages.
- **Same programme, backup stream** when a feed falters.
- Log song titles (never audio) over weeks to see what patterns exist.

Measured numbers and limits: [station data analysis](./ideas/astra-station-data.md).

## Sharing

- Follow midnight (above).
- "It's morning back home": a live postcard to someone abroad.
- "Where am I?": guess the place from the radio. No points or streaks.
- "Today's sunrise": one place a day where the sun is coming up.

## Plan: swipe, sharing, other devices (2026-12-10)

Discussed with the owner after 1.2.0 (8) went to production at 20%. Ideas, not commitments. Order matters: each step uses the one before.

### 1. Share links that open "Listen live"
- A shared station link opens the app (or site) on that station and waits for one tap on "Listen live". No autoplay.
- The ticket picture travels with the link.
- No accounts. Links are the whole social layer for now.
- Later: "It's morning back home", a live postcard to someone abroad.

### 2. Vertical swipe player
- A full-screen now-playing view: swipe up for the next station, down for the previous one. Cover or photo, place, local clock and the live title fill the screen.
- Live streams tune instantly, so swiping is cheap.
- The app already has next and previous, hour tints and the full-bleed heroes. The new work is a vertical pager over a station queue.
- What comes next is the real design question. Queue from the current context: the same sound, the same place across hours, or "where it is morning now". A random order would feel arbitrary.
- Builds on the place-and-hour shortcuts (Codex branch `codex/android-shortcuts`).

### 3. Other devices
- Chromecast, Android Auto and car or Bluetooth are three separate jobs.
- The app was built on Media3 with Cast support. Not yet checked end to end: test casting to a real device and record what works.
- Android Auto is the biggest of these and needs Google's review. Later.

### 4. Shared data and an API
- One vocabulary (sounds, moods, languages, places, spellings) read by web, Android and any plugin. It orders the swipe queue and powers "Where else is this sound?" and the shortcuts.
- Station finder as a small API (and MCP): ask for trance, get live stations with city and listen links. Audio stays with the broadcaster.

### Later
- Listening together needs accounts and a server. Hold it until link sharing shows people use it.
- A file to move a Passport between devices.
- Data saver.
