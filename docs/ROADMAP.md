# Roadmap

Product face: **Elsewhere**. Repo heritage name: Radio Passport. Positioning: live radio from someone else's now. Rule that never moves: **never charge to hear radio**. Public streams stay public.

Shipped status updated December 23, 2026. What exists is in [FEATURES.md](./FEATURES.md); dated history is in [CHANGELOG.md](./CHANGELOG.md).

## Done

- Departures Hall home: sky, sticky gates (search, hour rail, Atlas door), departures board with clocks for stations with a real longitude, recent stamps, first-visit "How Elsewhere works" card. No globe.
- The desk (`/listen`): sky, boarding pass, on air (never invents a title), Ask the desk, postcards, station file, departures.
- The Keeper: one character, one voice file, states, murmurs, questions routed by Jev (`jev-1.16.0`) with a keyword fallback, Gemini Decision 2 fact quality gate, persistent memory, wry arrival voice, knowledge mode from Wikipedia snippets, verified topic chips, stamp blackout lifecycle, honesty labels.
- Passport and stamps (60 seconds), kept signals, anonymous A → B listener trails (`/api/trail`), no streaks.
- Tickets: `/ticket/<uuid>.png`, `/t/<uuid>` link previews (with subtle Google Play nudge), ticket sheet with Card, Story, and scannable SVG QR mode, friend arrival card.
- Listen Together live rooms (`/r/<code>`): Cloudflare Durable Objects with SQLite + WebSocket Hibernation, live listener counts, zero accounts, host-synced station hopping, QR/link sharing, and `/?room=<code>` arrival bar.
- Cloudflare Workers production hosting (`elsewheremusic.com` & `www.elsewheremusic.com`), `npm run ship` single-command build/deploy, and Cron-driven offline Stream Health Triage (`/admin` Stream Health tab, runs every 3 hours off the audio path).
- The room's light: hour-driven foliage light, landing sweep, gust, gyro parallax, reduced-motion handling.
- Night and Day rooms. Unified Atlas (`Places` / `Sounds` / `Artists`) matching Android.
- Round app icon everywhere: transparent favicon, maskable and any PWA icons, iOS touch icon, lock-screen artwork.
- Error and 404 pages inside the standard shell; shell scroll guard for iOS.
- Perf and reliability: parallel shelf probes, 2.2s probe give-up, 5-minute home catalog cache with last-good fallback, probe-ahead skip to a live HTTPS signal, system-pause handling.
- Artist pages with dedicated streams, compact portraits, related stations and a labelled notebook.
- Genre skies with available subgenres, Trance and Other skies within reach on phone and desktop.
- Book Spread for Hall, Atlas and Desk on supported unfolded and touch layouts.
- Lock-screen track metadata, AirPlay, Cast and a sleep timer.
- Tabbed `/admin` dashboard with KPI tiles, traffic sources, geography, community trails, and Stream Health triage.
- Legacy unmounted globe/cover files and obsolete `public/` assets removed.
- Native Android app (`com.elsewheremusic.app`, Jetpack Compose + Media3 + Cast) shipped to Google Play Production (`1.7.4 (21)`): steady header Share with vector QR ticket sheet & copy-link, Keeper memory, trails, 18s live titles, tactile long-press Card Lift, 2-line station name clamping, and verified App Links (`/t/*`, `/artist/*`, `/genre/*`).

## Next

1. **Smoke-test Android `1.7.4 (21)` on a real phone** once Play review approves it: test header Share QR scan between two phones and `/t/<uuid>` links inside Instagram/WhatsApp.
2. **Enable Play crash/ANR reporting:** turn on Google Play Developer Reporting API on Cloud project `873660545953` (`hello@miraiseasonsgroup.com`) so `android/play-check.py` stops returning `403`.
3. **Refresh Play Store listing visuals** to match `1.7.4` UI (Places / Sounds / Artists tabs, Card Lift preview, in-room QR Ticket Sheet, Keeper desk).
4. **On-demand audio recognition** for stations that send no title (off the audio path, clearly labelled as a Keeper guess; needs an AudD/ACRCloud key from the owner).
5. **Refresh the Claude Design System artifact** (https://claude.ai/artifact/KKCEZDJp8YyEuvQhSjaJEg, now v21) to include Departures Hall, tickets, QR mode, Listen Together rooms, and the environment light.
6. **Second launch Reel (Google Home / Cast)** demonstrating live station casting from Android onto a speaker.
7. **Owner test on iPhone** after each UI pass: keyboard on the home, keeper sheet, desk, ticket sheet (Card / Story / QR), and live listening room bar.

## Deferred (needs something we do not have yet)

- **Correspondent** paid tier: $6 a month or $60 a year, never named Premium, never a stream paywall. Idea dates from August; not started and not confirmed as current intent. Needs accounts and Stripe; do not turn on billing while there is no launch.
- iOS native app (Android native app is shipped on Google Play).
- The "app interest" question in the secret room collects a local yes; nothing reads it yet.

## Will not do

- Streaks, XP, scores, feeds, NFT stamps.
- Paywalling a city, a stream, the Atlas or Land here.
- AI on the audio path, or invented track titles.
- Animated favicon.

## Docs map

[README.md](./README.md) is the index. Domain and deploy: [DOMAINS.md](./DOMAINS.md), [DEPLOY.md](./DEPLOY.md), [TROUBLESHOOTING.md](./TROUBLESHOOTING.md).
