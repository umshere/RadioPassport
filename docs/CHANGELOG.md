# Changelog

Newest first. Sections from 2026-08-16 to 2026-09-27 were written afterwards from the commit log; earlier ones were written at the time. The current feature list is [FEATURES.md](./FEATURES.md).

## 2026-12-08 — Whole sentences, one KEXP

- **Postcards and Keeper answers** no longer cut a sentence at an abbreviation: "most populous city in the U.S. state of Washington" had been shown as "in the U.S.". One splitter (`app/utils/sentences.ts`) now serves facts, answers and artist cards.
- **Nearby stations** leaves out the current broadcaster, and repeats of one, when they are listed under another stream address.

## 2026-12-08 — Android 1.1.0 (5): Keep, resume, Recently played, shortcuts

- The heart keeps a station; stamps are only earned by listening. Kept signals show in the Passport.
- The app reopens paused on the last station and shows a Recently played row.
- Long-pressing the icon offers Surprise me, Last station and Passport.
- The sleep timer now fires after the app is swiped away. Cast with the app swiped away is not covered.
- Published to Internal testing only. Production waits for the 1.0.3 review.

## 2026-12-08 — Android 1.0.3 (4): nearby shelf fixes

- Nearby cards are headed by the station name, with city or state under it, instead of the country or a bare state code.
- The current broadcaster, and repeats of one, are left off the shelf.
- Uploaded from the command line (keyless, Gradle Play Publisher), published to Internal testing, and submitted for Production review in all countries on 2026-12-08. The postcard sentence fix shipped separately on the web (`27782c6`).

## 2026-12-08 — Kerala, Malayalam and Gulf stations on Web and Android `1.0.2`

- **Web (`9b10aca`):** `curatedStations.ts` grows to 32 live-checked HTTPS streams: Akashvani Kerala centers (Kozhikode, Calicut, Manjeri, Thrissur, Devikulam, Kavaratti, FM Rainbow Kochi, VB Malayalam, Raagam Classical), Radio Mango, Radio Macfast 90.4 FM, four Luminous Radio feeds, and Radio Suno 91.7 / Radio Olive 106.3 in Doha. `qatar` aliases to `qa`. A `malayalam` catalog query now returns 80 stations. `assetlinks.json` carries both signing fingerprints.
- **Android `3 (1.0.2)` (`android/native-app` `647f067`):** the same 32 streams in `CuratedStations.kt`, Luminous Radio gets Thiruvananthapuram coordinates, `17/17` unit tests, published to Play Internal testing (`421 KB` update).
- Streams that failed the live check (Club FM UAE, Hit 96.7, Radio DC, Gold 101.3, Luminous Urdu) were left out.

## 2026-12-07 — Native Android app on Play Console Internal testing + catalog, region & failover upgrades

- **Play Console Organization & Internal testing (`1 (1.0)`):** Set up `Elsewhere` (`com.elsewheremusic.app`, App ID `4976210409344652220`) under verified organization **Mirai Seasons Group LLC** (Developer ID `6371021912164004314`). Completed `12/12` app setup tasks (Store settings `Music & Audio`, Privacy policy, App Content declarations, IARC ratings `ESRB 10+` / `Play 3+`, Main store listing with all 6 graphics). Added Play App Signing SHA-256 (`B6:52:...`) alongside the Upload Key SHA-256 (`52:F7:...`) in `public/.well-known/assetlinks.json`. Published Internal testing release `1 (1.0)` (`5.06 MB` phone install size) to `Mirai Internal Testers` (`https://play.google.com/apps/internaltest/4699525775740189031`) and verified on Pixel 10 and Samsung Galaxy S9.
- **Android catalog, search, regional drilldown & stream failover (`android/native-app` `80a29f2`):**
  - Added 14 live-verified curated HTTPS regional & global streams (`CuratedStations.kt`, including Kerala/Malayalam feeds) merged automatically across country, language, and search views.
  - Added stream URL deduplication, HTTPS/bitrate quality scoring, failed-stream demotion, State/City region chip extraction, and Haversine `nearbyStations` ranking (`StationRanking.kt`).
  - Added Indian & global spelling/typo aliases (`SearchAliases.kt`) and concurrent 5-endpoint Radio Browser search with 5s timeouts, `fetchCountryStateStations`, and a 10-minute TTL cache in `ElsewhereApi.kt` (fixing the `stations=8000` 15-second timeout via a safe `stations=250` fallback).
  - Added session stream health/latency tracking (`StreamHealthTracker.kt`), Atlas region chips, Desk `NEARBY STATIONS` shelf, and inline `RETRY` / `NEXT NEARBY →` Dock failover (`17/17` unit tests in `ElsewhereModelsTest` + signed R8 `bundleRelease` passing).

## 2026-12-04 — Trance, subgenres and compact listening pages

- **Trance** joins the illustrated By sound shelf and has its own page at `/genre/trance` (`c8009e1`). Exact catalog tags add subgenres across all 16 genre definitions. A subgenre appears only when at least one matching station passed the directory's last stream check. Counts reflect the stations returned to the page (`c4d7016`).
- **Genre pages** separate the title and playback controls from a slim interactive 24-hour dial. On wide screens the station list scrolls beside Other skies. On phones subgenres and the genre shelf swipe horizontally, with Other skies before the station list (`00a62d1`, `767ace9`).
- **Artist pages** pair a compact portrait with the dedicated station controls and keep the Keeper's notebook labelled. The large hour tiles are gone. Related genre links and a scrollable list of named stations sit under the live total; rows play and pause through the shared player. The dedicated stream has a small playing indicator that respects reduced motion (`c776e75`, `0cff671`).

## 2026-12-03 — Playback controls and speakers

- Real station-supplied track titles and available artwork can appear on the lock screen. Added Safari's native AirPlay picker when available, and a dock sleep timer (15, 30 or 60 minutes) that pauses when it ends (`99ce69a`).
- The dock can use Google Cast on supported browsers. Playback hands over to Google's default receiver and the dock remains the control surface (`d5b75e4`).

## 2026-11-29 to 2026-12-01 — Artist posters, genre skies and Book Spread

- Added artist and listening-theme pages, genre skies, station logos, instrument covers, sound tickets and the Home By sound shelf. The December 4 entries above describe the current layouts. Pink Floyd received a credited Earls Court photo (`f64533a` through `56e20e4`).
- The Hall, Atlas and Desk use a Book Spread on supported wide touch layouts. Play and pause marks use SVG to avoid emoji substitution (`44d6bf5`, `f9dcd36`, `3fefe29`, `0325802`).
- Added Mirai Seasons Group credit to the footer, About page and README (`18d327e`).

## 2026-11-08 to 2026-11-26 — Listening trails, unfolded layouts and lock screen stability

- The Keeper's Route added curated artist streams and Malayalam themes. Home gained illustrated artist chips, and the Desk gained searchable style tags and a playable recommendation near the top (`4bbf096`, `801db41`, `dec2e51`, `0d7568e`, `92dbb6a`).
- Adapted phone cover and unfolded layouts, kept Atlas browsing open while tuning, and fixed an Android lock-screen playback issue (`48ed8b9`, `b7d1bff`, `6f1304b`).
- The ship script now watches the exact Git-triggered Vercel deployment through GitHub commit status (`b26e438`).

## 2026-10-18 — Mobile playback, HLS, server guards

- **Playback on phones.** Removed the forced CORS mode so streams without `Access-Control-Allow-Origin` play; a progress watchdog retries a silent stall after 10s and again on `online`; bfcache restores resume; clearing a source calls `load()` so the old connection stops; autoplay and abort rejections no longer mark a station dead.
- **HTTP streams** are tried as HTTPS first, with an honest "only speaks HTTP" notice when the host has no TLS. iOS requests the playback audio session and shows a one-time silent-switch hint.
- **HLS.** Safari/iOS plays HLS natively; Android/Chromium lazy-loads hls.js in a separate chunk (~150KB gzip), with one recovery attempt per network or media error and no `rp_retry` on playlists. Video-only masters are skipped; HLS never polls for ICY titles.
- **Server guards.** `/api/now-playing` and `/api/stations/probe` reject private, link-local and metadata hosts and re-check every redirect. `/api/ai/interpret` (30/h) and `/api/ai/recommend` (30/h) are rate-limited per listener.
- **Data Saver.** Auto-skip prefers lower-bitrate stations when `saveData` or 2g is reported.

## 2026-09-29 — Departures Hall, tickets, the room's light, the round mark

- **Home is the Departures Hall.** Sky (city flip-clock, Keeper line, Land here), sticky gates (search, Dawn/Midday/Dusk/Night, Atlas door), a departures board, recent stamps. The globe and the phone sheet are gone. Board rows with no coordinates show a rough clock from the country's centre.
- **The desk redesigned** (`/listen`): sky, boarding pass, postcards ("out of my notebook, not the station's word"), Ask the desk, next departures. The change-gate field is square, full width, always on. Nav reads Elsewhere, Atlas, Desk.
- **How it works.** First-visit card on the home, a plain About page with a generated desk scene and numbered cards, a quiet "How it works" link in the site bar and a square "?" on phones. Error and 404 pages now render inside the standard shell.
- **Tickets.** Every share sends a printed boarding pass: `/ticket/<uuid>.png` (1200x630, story 1080x1350), `/t/<uuid>` with per-station link preview tags, a ticket sheet, an arrival card for the friend. Before that, a plain `/?tune=<uuid>` link and `/api/station` (same day).
- **The room's light.** One fixed foliage-light layer that follows the hour: real branch-and-leaf sprites (our own drawing), colours by hour, clipped to the sky panel on desktop, gust on hour, page and station change, gyro parallax on phones, and a landing sweep of about 190 degrees on every load that settles. Tuned several times the same day (visibility at night, phone strength, arrival timing).
- **Round app icon everywhere.** Transparent favicon, Android maskable and any icons, iOS touch icon, lock-screen artwork. No more black square around the mark.
- **Keeper.** The Keeper became a character with one voice file (`keeperVoice.ts`): landed, stamped, off we go; unasked murmurs with grounded facts, a "Worth knowing" feed, topic chips, hush; sheet v2 (ask first, one panel at a time); pixel sprites cut to transparent. A system pause (call, Siri, Bluetooth) now stops the player state; generic programme lines (UK Top 40) are not treated as songs. iOS sheet rows no longer overlap.
- Shell scroll guard so the iOS keyboard cannot leave the header out of view.

## 2026-09-28 — The Keeper arrives, Theater becomes the desk, CSS split

- The floating night clerk and its sheet; dark-launched `/api/keeper/route` and `/api/keeper/ask`, then live behind `KEEPER_ASK_ENABLED`. Questions route through Jev (TypeSafe System One, 1.2s race, keyword fallback). Knowledge mode answers a named artist, genre or place from a Wikipedia snippet, labelled as the Keeper's notebook.
- Theater became the desk; the animated constellation and about 285 lines of dead Theater CSS and their helpers were deleted.
- `tailwind.css` split into ordered files under `app/styles`; tests read the cascade through `readAppCss()`.
- UI primitives (`Button`, `ButtonLink`, `Chip`, `Eyebrow`, `Row`, `Sheet`), one button-state grammar, `--rp-*` tokens retired, 44px phone targets, global focus ring, Mantine dropped from the first-load bundle, `Index()` shrunk from 1,247 to 488 lines by extracting hooks and components.
- Phone: search is a 48px square bar; skeleton rows while loading; probe gives up on a silent host after 2.2s; first-visit hook line; readable station rows. Hour rail marks the listener's own hour.
- Anonymous usage beacon (`/api/usage`); dock shows the cleaned track title; Åland-flag guard (state naming another country wins).

## 2026-09-15 to 2026-09-18 — Secret trail, ring, reliability

- Elsewhere secret room trail (misplaced hour mark, then the room between hours).
- Stamp ring clocks the minute, then rests as the mark; passport book keeps six slots and names each replay; probe-ahead skip lands on a live HTTPS signal; availability honesty pinned to wall-clock.
- Board rides as a sheet on the phone; theater companion tells place, hour and evidence.

## 2026-09-04 to 2026-09-11 — One band, split-flap board, water

- One mobile band on every page (Elsewhere, Atlas, Theater tabs; later renamed Desk). App-shell continuity and intent URLs.
- Split-flap live board with a rotating idle window, drums that churn the charset, capped so it settles in under a second. Hour taps are time travel; Atlas rows wear flags; country land deals the instant board.
- One toast channel for stamps and stream notices; dock owns the transport; one shared seek shell.
- 60-second cache for repeat catalog queries, 5-minute server cache for the home catalog; outages never cached.
- Theater sky moved through dots-and-damping and a "water" phase (both later removed).

## 2026-08-16 to 2026-09-02 — Ship script, Theater knowledge graph, phone home

- `npm run ship` (single Git-triggered build). Seek moved into the sticky bar. Theater as a navigable knowledge graph (later removed). Share card still. A catalog outage says "Signal lost", not a false "No signal". 15s deadline on `/api/ai/recommend` so Surprise always lands. Unmounted legacy files deleted. Graphify knowledge graph wired into agent briefs.

## 2026-08-15 — The letter runs; the sky recedes

The cover sits at four lines. A foil `more` opens the rest; `less` folds it back. Facts still stop at six. As you go, the constellation scales down into a ribbon so the folio has room; scroll back and the night opens again. A shallow page still refuses to fold, so the sky cannot claw the scroll.

## 2026-08-15 — The sky is a galaxy, and the figure reads again

The room leans against a real night: a seeded milky river, ~200 grains of dust in three depths tinted bone, foil and ether, brighter grains carrying a cross flare, a breathing nebula, and a vignette that settles the edges. Home keeps the same night behind the globe.

The figure was drowning in its own gold. A filed sky drew hundreds of faces and every star roped to everything in reach, so the constellation stacked into crumpled foil. Faces are capped at the tightest fourteen and each star keeps at most three threads — the mesh is a figure again, not a web. Crowded families fan on a golden angle instead of queueing down the page in a column.

Scrolling the theater folds the sky, giving the folio room to be read — but only when there is enough page left to reveal, so a shallow room never fights the scroll.

## 2026-08-15 — The sky becomes knowledge

The constellation is a graph now. MusicBrainz relations and the cover AI return real nodes and edges (`wrote`, `composed`, `featured in`). About ten seconds after the dossier files, one second-ring pass may add a few more stars — they keep their seats and ignite with a birth ripple. The lacquer disc prefers those knowledge threads and names the relation mid-edge. Behind the mesh: seeded dust, a faint nebula, a rare meteor. Reduced motion keeps a still sky. Nothing is invented.

## 2026-08-15 — Filed sky stays inhabited

Filing the cover no longer ghosts the constellation. The mesh keeps its glow, place and track names stay on the stars, and the lacquer disc keeps walking. Isolated clusters are spanned so the disc never crosses empty sky. Sentence-length facts do not become labels. Home station rows use the station plate when Radio Browser sent one; otherwise the Elsewhere mark — not a clipart play triangle.

## 2026-08-15 — Theater sky and folio

The constellation is no longer wallpaper behind the type. Desktop gives it the right column, the way home gives the globe the page. Phone puts it first as a sticky sky, so the traveler stays visible while you read. Type stays a letter. Filed facts walk a foil meridian — the same grammar as the sky — and YouTube / Wiki sit as foil marks. Hollow Yes/No facts and artist/title echoes do not file. The cover AI is asked for a journey, not a schema dump.

## 2026-08-15 — One room for the current land

The current land is one object now (`roomStore`), keyed to the station. Land / next / prev opens a new room. Classic Vinyl HD cannot keep talking about New York after Wisconsin is on the air.

The dock is the only writer. Home and Theater only read. An honest template caption sits immediately; AI dispatch may replace it. When ICY sent a title, free trivia files first — Cover Art Archive, then iTunes, then Wikipedia, plus MusicBrainz facts — so the plate does not wait for Gemini. AI cover may upgrade the sentences. No Firecrawl. Leftover insight sheets stay unmounted.

## 2026-08-14 — Hours sit on a horizon

Boxed hour chips are gone. The four hours are stops on one foil hairline; each point's height tells the time — midday above the line, dawn and dusk on it, night below. The chosen hour fills its point in foil. Same grammar as the header Day/Night pin. Atlas stays on that row at every width, marked as a doorway by a 14px CSS globe (ring, meridian, equator) before `ATLAS →`. It is never a fifth stop and never takes its own line. Filter logic is unchanged.

## 2026-08-14 — Land is a stamp

The land control is a customs stamp inked in lacquer: bone hairline frame, mono kicker (`EW · ARRIVAL` / `RE-ENTRY` / `DEPARTURE` / `RETURN`), city in italic Newsreader. Press stamps — a 2px drop. The dock play disc has a foil rim; a needle mark tours it while live. The Theater stage no longer carries a second transport. Atlas and `← Elsewhere` draw a foil meridian on approach.

## 2026-08-14 — Passage

Every room arrives the same way: the page rises out of dusk, the foil rule draws itself, and the name lands last. One settle ease (`--ew-settle`). The station name re-lands when the station changes, not just on navigation; a new ICY title settles the track line the same way. Overlays rise behind a dusk veil. The loading hairline is a foil meridian sweep. Transform and opacity only; reduced motion turns it all off.

## 2026-08-14 — Phone globe is a tap strip

On a phone the city name no longer sits on the globe. The ball is a 180px strip; the coverline and telemetry sit under it, then Land here. The hover tip does not show — tap lands. Desktop is unchanged: the cover still lives in the corner of the page globe.

## 2026-08-14 — Theater files the cover

Opening Theater no longer walks `← Elsewhere` when the track dossier arrives. The back link is sticky; the city stays put above a reserved well. The room itself is a foil constellation of released metadata — place, tags, language, signal, then ICY and facts when they arrive. Missing fields do not get stars. Kindred families connect, so two stations draw different skies. While filing, the lacquer disc walks those edges and names the star it is on. Existing stars keep their seats when a new field arrives. The dock is the only ICY poller; trivia requests join instead of restarting. Not a boxed spinner. Theater reads the dock’s live metadata instead of starting a second ICY poller.

## 2026-08-14 — Atlas fits the phone

Country rows were sizing to their text (~555px) and sliding off a 390px screen. The atlas grid is now `minmax(0, 1fr)` on small viewports; overlay titles wrap.

## 2026-08-14 — Day / Night room

Night stays the default Elsewhere room. Day is a morning-edition paper palette (warm stock, iron-gall type, same lacquer seal). The pin sits with the solar-hour chips and is labeled Night / Day, never Light / Dark.

- Tokens flip on `data-atmosphere="day"`; Tailwind colors read the CSS vars
- Globe becomes a lithograph plate in Day; lacquer cities stay
- Stored in `elsewhere-atmosphere`; boot script prevents a night flash
- 404 wallpaper stays night. Station art discs stay night windows

## 2026-08-14 — First load drops Mantine

The live shell no longer wraps every page in `MantineProvider`, and `app/tailwind.css` no longer imports Mantine or leftover travel-stack / hero CSS. Tailwind only scans the mounted product files.

- Passport stamps stay type (`IN · India`), not flags — see `docs/DESIGN_SPECS.md`
- Leftover screens (`CountryFlag`, AtlasGrid, RetroTuner) stay on disk, unmounted
- Contract: `tests/unit/elsewhereProduct.test.ts` → live stylesheet

## 2026-08-14 — elsewheremusic.com is the live host

- Apex `elsewheremusic.com` serves the app (Cloudflare DNS-only → Vercel)
- `www.elsewheremusic.com` also serves
- `radiopassport.art` and `www` 308 to the apex
- Tailscale MagicDNS can hide the new name locally; public DNS is fine
- Agent runbooks: `AGENTS.md`, `docs/DOMAINS.md`, `docs/DEPLOY.md`, `docs/TROUBLESHOOTING.md`
- Skills: `/elsewhere-deploy`, `/elsewhere-troubleshoot` (Grok + Claude)

## 2026-08-14 — Globe stays lit on every search

Language and tag searches (tamil, malayalam, jazz, a city name) were filling the list and emptying the globe. Radio Browser usually omits `geo_lat` / `geo_long` on those rows. The homepage globe used a geo-only feed; the search globe required real coordinates and went blank.

- Any query of two or more letters keeps the world globe up until the catalog lands
- Stations without coordinates plot on their country center (ISO code, not a Tamil-only list)
- Globe turns to the densest matching country
- Country centers are locator-only — they are never written back onto `Station`
- Contract: `app/components/radio-passport/globePlaces.ts`
- Tests: `tests/unit/elsewhereProduct.test.ts`

Also in this stretch, already on `main`:

- Every on-screen control belongs to the land → intent → tune → inhabit → stamp → next loop (`productFlow.ts`)
- Empty search / atlas / passport / mix surfaces offer a button, not copy-only
- Stamp ring and INKED toast open the passport from `/`, `/listen`, and `/about`
- Globe holds still under the pointer so a city can be landed
- `public/FTS.jpeg` is the 404 wallpaper
- Hour / search / mix / passport no longer leave a leftover intent on the wrong surface

## 2026-08-13 — Elsewhere

The product face is **Elsewhere**. Radio Passport remains the repo / heritage name.

- Editorial home: coverline, night-earth globe, Land here, solar hours, same-hour cities
- Globe intelligence: HTML tooltip (city / region / station / count), rotate-to-face, play lead station
- Intent + voice + Surprise mix; interpret + dispatch APIs
- Heuristics gateway, model locked to `deepseek-v4-flash`
- Intent mic is a thin line-art mark (no emoji)
- Prod Gemini default is `gemini-2.5-flash`; dispatch/trivia use Flash then Gemini, not templates-only
- Theater dossier (summary + facts) only when a station sends a track title
- Country / language catalogs fetch the real set, then keep likely-live streams
- Search names itself in the bar (`Searching` → `N live`) and on the list
- `/listen` theater, honest ICY empty state, 60s passport stamps
- Brand mark, SVG favicon, Issue 01 about; Tuning overlay and old header unmounted
- Mobile dock / cover / theater
- Roadmap (launch + Correspondent): `docs/ROADMAP.md`

## 2025-12-08 — Visual Redesign & Player Improvements

### Improved

- Restored and enhanced Hero glass surface — frosted, feathered, and blended seamlessly with the page background for a cinematic overlap with the new wide hero artwork (`RPHERO_WIDE.png`).
- Reworked floating music notes animation in `HeroSection`: natural "music wind" effect, staggered timing, and now conditionally visible only when audio playback is active.
- Major visual redesign for player surfaces (`PlayerDock`, `MinimalPlayer`, `PassportPlayerFooter`) — warm gold/amber gradient accents, animated shimmer and sparkles, pulsing play controls, and more dynamic progress visuals across desktop and mobile.
- Restyled `StationCard` and the mobile `CompactStationCard` to match the new warm/vibrant aesthetic: glowing active states, warm gradients for fallback art, updated buttons, and responsive polish.
- Improved hero/mini-player blend on mobile and desktop for a cohesive, elevated "wow" experience across pages.

### Docs

- Updated `docs/UI_REDESIGN_PLAN.md` with implementation notes for the new hero, PlayerDock, and card styling changes (visual polish, mobile behavior, and TODOs for follow-ups).

## Fixed

- **SceneManager Module Resolution**: Fixed AtlasScene loading error by replacing dynamic string interpolation with explicit scene registry to ensure Vite alias resolution works properly
- **SSR Hydration Issues**: Resolved infinite loops, hydration mismatches, and client/server rendering differences through comprehensive fixes including Zustand SSR stability, deterministic animations, and client-only rendering utilities
- **Card Layout Improvements**: Enhanced travel log card layouts with better spacing, typography, and visual hierarchy including folder tab badges, metadata optimization, and responsive design
- **Travel Log Simplification**: Streamlined travel log from complex interactive player to clean roadmap view, removing redundant controls and excessive animations for better performance and UX

## Added

- Travel Trail player: horizontal strip with inline controls and journey line
- Station normalisation layer (`utils/stations.ts`) for consistent Radio Browser ingestion
- Docs refresh describing the new player lifecycle and API hygiene
- Reliability badges and trending chips on travel trail + station cards

## Improved

- Quick Retune and atlas transitions updated for the always-on travel trail
- Country/station fetches now pass through the normaliser (country loader, explore, surprise, preview)
- README now highlights stream health opportunities and the new architecture
- Station sorting now prioritises healthy/trending streams across recent, explore, and quick-retune flows
- Travel trail integrates the active card into the strip with dotted progress and keyboard access

## Docs

- Consolidated docs under `docs/` with an index and this changelog
- Updated root README links to documentation

## Notes

- Playwright tests updated areas require alignment (see TESTING_GUIDE for running locally). Before merging to main, run tests and update snapshots if UI changes are intentional.
