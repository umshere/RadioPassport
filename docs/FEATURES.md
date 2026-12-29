# Features

The product reference. Artist, genre and playback entries reflect the December 4, 2026 release. Each entry describes what the listener sees, where it lives, and the constraint that matters.

Elsewhere is live radio from someone else's now. The listener picks a place or an hour, hears a real station on the air in another city, and after sixty seconds that city is stamped in their passport. A dry pixel-art clerk, the Keeper, keeps the desk. Live at https://elsewheremusic.com. Hearing radio is always free.

## Product rules (they bind every feature)

- Never charge to hear radio.
- Never invent a track title. If the stream sends none, say so.
- Never put AI on the audio path.
- Anything the station did not say is marked as the Keeper's own notebook.
- No streaks, no XP, no scores. A stamp is a record of where you listened.
- Never `AbortController.abort()` a Remix fetch (use `Promise.race`).

## 1. Pages

| Route | Name | File |
|---|---|---|
| `/` | The Departures Hall (home) | `app/routes/_index.tsx` |
| `/listen` | The desk | `app/routes/listen.tsx` |
| `/artist/<id>` | Artist or curated listening theme | `app/routes/artist.$id.tsx` |
| `/genre/<slug>` | A sound's sky | `app/routes/genre.$slug.tsx` |
| `/about` | How it works | `app/routes/about.tsx` |
| `/legal` | Terms, privacy, credits (quiet footer link; no banner, no gate). Keep it true to what the code does | `app/routes/legal.tsx` |
| `/t/<uuid>` | Ticket link (share page) | `app/routes/t.$uuid.tsx` |
| `/secret-room` | The room between hours (easter egg) | `app/routes/secret-room.tsx` |
| any other | 404 inside the standard Shell | `ErrorBoundary` in `app/root.tsx` |

Navigation is three places: **Elsewhere** (`/`), **Atlas** (`/atlas`, its own page; old `/?atlas=1` links redirect there), **Desk** (`/listen`). `app/components/BandNav.tsx` draws it: a rail in the site bar on desktop, a fixed band at the root on phones. The site bar also holds Search, Passport and Settings. When a station is loaded, even while paused, Share appears beside Search and opens the current station’s ticket. Phones show the share icon alone. Settings still includes “Send a friend a ticket” and “How it works” (`app/components/SiteBar.tsx`).

### 1.1 Home: the Departures Hall

On cover screens, the home is one scrolling column. Unfolded and supported touch layouts use separate Tuning desk and Departures panes. See [responsive display behavior](./RESPONSIVE_DISPLAY_PLAN.md). Code: `app/routes/_index.tsx`, `app/components/home/*`, `app/hooks/home/*`, `app/services/home/homeBoard.server.ts`, `homeShelves.server.ts`, CSS `14-home.css` and `08-home-board.css`.

**The sky** (`HomeSky.tsx`). The arrival city's sky at its own hour: tint by the hour there, sun or moon where it stands, a split-flap clock ("21:04"), the city name on split flaps, country, flag, hours ahead or behind the listener, and the Keeper on the horizon with one line. The play action is **Listen live** on a first visit and **Resume listening** when there is a last station. Status chip says On air or Now leaving. The Day/Night toggle sits in the sky head.
- No coordinates, no clock and no sky. Nothing is guessed except the board clock below.
- While a question is typed the sky folds to one flap line: the query.

**The gates** (`HomeGates.tsx`). A sticky rail under the header with:
- the search field (`SiteSeekRail`, 48px, square, always on; a real child of its rail, never a portal because Safari drops portaled forms out of sticky boxes),
- **Browse by place** beside search opens Atlas,
- the hour rail: Dawn, Midday, Dusk, Night (`HourRail.tsx`). Tapping one shows live stations where it is that hour right now. It marks the listener's own hour with a dotted underline.

The field takes a short query (catalog search), a sentence (`/api/ai/interpret`, may fire a world mix), or the Surprise button (AI world mix, `IntentBar.tsx`). Two or more letters count as a seek (`SEEK_MIN` in `homeModel.ts`).

**The departures board** (`HomeDepartures.tsx`). Station rows, each with its local time on flaps, tinted by its hour, a heart to keep it, and the station art or the Elsewhere mark. Tap a row to board it. Shows 8, then 16, then 32 rows ("More departures"); a seek answer shows up to 32. "Fresh board" reshuffles. Phases: arrive, seek, hour, aboard, empty (`homePhase()` in `homeModel.ts`); each has its own Keeper line (`homeKeeperLine`).
- Rows show local time when the station has a real longitude.
- The board is the top 240 stations with geo from Radio Browser, cached 5 minutes on the server. An outage serves the last good board (`homeBoard.server.ts`). The document itself is `no-store`.

**The landing band.** From 700px the arrival card (`HomeSky`) sits beside the gates (search, Surprise, the four hour buttons, Atlas); under 700px they stack and the gates stay sticky. From 960px the roaming Keeper replaces the figure drawn in the card.

**Your stations** (`HomeShelfRows.tsx`). Tabs: **Saved** (the hearts), **Recently boarded** (`playedStationIds` joined to the pool, hearts and trips for the snapshots) and **Trips**. A trip is an optional named group: "+ New trip" names one, and the + button beside every heart ("Add to a trip", `TripPicker` in `HomeCard.tsx`) adds or removes a station. Stored in this browser only: `localStorage["elsewhere-trips"]` (`app/state/tripsStore.ts`; up to 12 trips of 40 stations, each station a slim snapshot like hearts). Nobody has to make one.

**Shelves** (`homeShelves.ts`, pure; `HomeShelfRows.tsx`). Horizontal rows of station cards (art, local time tinted by the hour there, name, place, one label), each with a one-line "why" and a count; up to 16 cards. Phones scroll them sideways.
- **Hour shelf** ("Where it's morning/…/the small hours"): the real local clock; stations with no clock are left off. The hour is the lit hour button, else one away from the listener's own, else the fullest. No labels needed.
- **Label shelves** ("Mostly music, hardly any talk", "Voices: talk and news", the two biggest music families): built in the loader (`homeShelves.server.ts`) by joining the offline Jev labels (`stationLabels.server.ts`) to the live home pool. No model call per visitor; the labels file never reaches the client. A shelf with fewer than 4 stations is hidden; stations without labels are not on them. A card's label is label slot 1 (min confidence 0.6), else its format in plain words. Shelf copy never says what is on air this minute.
- **All departures** stays at the bottom: the board with More departures and Fresh board, plus a + beside each heart.
- While a question is typed, Your stations and the shelves hide and the board answers.

**The Keeper's hello** (`useSkyKeeper.ts`, `keeperWelcome.ts`). On landing he walks out along the sky's horizon, comes back, hops and says "Hi, welcome to Elsewhere" with **Ask me** and **Quiet, please** (hush). Again only after a 6 hour gap ("welcome back"; `localStorage["elsewhere.keeper.welcomedAt"]`). After that he takes the same walk every 16s or so when nothing is open. Hushed: no hello, no walks. Reduced motion: the hello, no walks. Where he roams (wide screens) the hello opens his roaming greeting instead.

**The Keeper as guide** (`useHomeGuide.ts`, on the roaming Keeper; 960px and wider). He greets on the landing band with **Show me around** and **Land here**. The tour walks shelf by shelf and points at one pick per shelf (`pickForShelf`: a card with a known clock, preferring one with a label and not the playing station; the card is outlined), with **Board it** and **Next shelf**. A hour button sends him to the hour shelf's pick; typing a search sends him to the search box (searching pose); idle, he wanders between picks; poking him reacts. Pick lines (`pickLine`) state only the station, its place, the local clock and the station's own label. Phones keep the edge float.

**Recent stamps.** Under the board, the last three stamps as postcards, only once there are stamps. They open the passport.

**The Keeper's guide** (`homeGuide`, `routeHomeAsk` in `homeModel.ts`; wording in `keeperVoice.ts`). The sky's bubble is the only first-visit help: a plain welcome line, and under the Land button two or three suggestion chips that fit the moment (How it works on a first visit, "Where it's {hour}" opposite the listener's own hour, Surprise me; while a station plays, Ask me about {city}). "Ask me anything" opens a small field: how-it-works, passport and free questions get his own answer, a bare hour hops the board, "surprise" deals a mix, anything else becomes a search. With `KEEPER_ASK_ENABLED` on, the sentence goes first to `POST /api/keeper/home` (Jev with two choices: what they want, and which hour; 1.2s server race, 2.5s client race) and `routeHomeAsk` rules answer instead on any miss. No model prose, nothing on the audio path. "More like this" on the sheet (`keeperSimilar.ts`) is plain rules too: language, then a genre tag, then the hour.

**Made for one artist** (`HomeArtistChips.tsx`; data in `keeperRoute.ts`, photos in `artistPhotos.ts`, wording in `keeperVoice.ts`). One sideways row of square artist photo chips above "All departures", no paragraph. It is the Keeper's first tour stop (`shelfId` `artists`, his pick is the first chip not playing, anchor `pick-artists-<uuid>`): tap a face to tune the stream given to that artist and open the artist page (the playing one is ringed). Global names lead, best known first (the `FAME` list in `HomeArtistChips.tsx` sets the order within a group): rock and pop, jazz/soul/country, Latin, roots and world, Indian film, then Malayalam (K. J. Yesudas, Kalabhavan Mani) last. About 48 artists since the 2026-11-10 world sweep (Radio Browser, each stream re-checked with a real GET; Africa and East Asia came back thin: only Tarkan and BTS have a dedicated MP3 stream). Photos are Wikimedia Commons files under free licences only, shrunk to 200px in `public/artists/<route id>.jpg` and credited on `/legal#credits`; a missing photo falls back to a letter tile. Pink Floyd now has a credited photo. The three Malayalam listening-theme routes have no face and are not chips. Copy says only what the station data supports, never what is on air. To add an artist: find a live https MP3 station dedicated to them, check it answers a real GET with audio, add a route (with its `group`) to `KEEPER_ROUTES` with a unique Wikipedia source, and add a free Commons photo to `artistPhotos.ts`. `keeperRoute.test.ts` checks groups, unique ids and stations, https, photo licences and the voice bans.

**By sound** (`HomeGenreStrip.tsx`) sits under the artist shelf. Illustrated sleeves open genre pages. The shelf shows genres with stations in the home or curated pool.

### 1.2 The desk (`/listen`)

Rebuilt 2026-10-17 (wave 2) to the "Desk — the Keeper roams" mockup. Cards, in phone order:
- **On air** (`DeskOnAir`): art, title/artist marked "sent by the station", and the station's name. When there is a match, the panel shows one related station with its match reason, a direct listen action, and **See all** for the shelf.
- **What this station plays** (`DeskPlays`): up to 3 plain-word labels from the offline Jev labels (label slot 1, family, format, at `STATION_LABEL_MIN_CONFIDENCE`), passed from the route loader (`allStationShelfLabels`) so `stationLabels.json` stays server-only; "The station's own tags (N)" reveals the raw tags. Unlabelled stations show raw tags.
- **You are not here** (`DeskPlace`): split-flap clock at the station's longitude, place, hour word + offset, spoken, signal, a light hour tint, stamp ring filling over the continuous minute (reads the dock's `--stamp-ink`; reduced motion keeps a static ring and line), passport count, send-a-ticket.
- **Ask the Keeper** (`DeskAsk`): the shared `KeeperCounter`.
- **Postcards** (`DeskNote`): one notebook note at a time, "One more note" for the next; labelled as the notebook, not the station.
- **Next on this shelf** (`DeskShelf`): `findSimilar` picks first, then the queue (`deskShelf`), each with its own clock; Change gate field under it.
- **The station's file**: unchanged, below when filed.

The Keeper hosts it (`useDeskKeeper`, pure rules in `deskKeeper.ts`), from 960px wide via the roam API: greets on the place card on landing, sits on On air while playing, walks to Ask when a question is asked (searching, then speaking; the answer stays in the card), runs to the site-bar passport badge (`data-keeper-anchor="passport"`) and hops when the stamp lands, goes to the shelf for "Somewhere like this" (Hop / Stay here), and wanders between cards when idle. Below 960px the edge float hosts the desk (it no longer hides on `/listen`). Removed: the "From here" clock and "Aboard N min" fields, and the six-postcard grid.

### 1.3 About ("How it works")

`/about`: the Keeper's welcome in his voice, a generated desk scene (`public/about/desk.webp`, `desk-wide.webp`), a "Where things are" list, five numbered steps (Land, Listen and get stamped, Send a ticket, Ask me things, Always free), the Day/Night switch, a Land button. Copy is in the route file; CSS `13-about.css`.

### 1.4 Atlas (page, `/atlas`)

Atlas is its own page (`app/routes/atlas.tsx`, `app/pages/AtlasPage.tsx`), reached by the Atlas door, the band tab or `requestOpenAtlas()` while playback continues. Countries sit on the left and the chosen country (`?country=`) on the right; on a phone one shows at a time and Back returns to the list. It opens on Popular (the 24 busiest countries). Region chips show that region busiest first, 24 at a time, and search spans every country by name, code or language. A country opens its station list with language filters. Playing a station keeps that list open, preserves the Hall's intent, and queues the displayed stations in order. The active row reports playback and signal failures. Grouping lives in `atlasModel.ts`. It reuses `AtlasOverlay` and `CountryOverlay` in their `page` form. The Passport is its own page too (`/passport`, `app/pages/PassportPage.tsx`); old `/?passport=1` links redirect there.
- `app/services/atlas/atlasGraph.server.ts` and `/api/atlas/expand` still exist (a catalog graph of country, language and station nodes) but no page calls them.

### 1.5 Passport overlay

The book: stamps as type (`IN · India`, city in italic), favourites ("kept signals"), ghost slots that open **Find a city**. Tapping a stamp replays that city (`resolveStampReplay`). Opened from the site bar, the dock, the INKED toast or `/?passport=1`. Code: `PassportOverlay` in `Overlays.tsx`, `passportPresentation` helpers, `app/state/journeyStore.ts`.

### 1.6 Artist and listening theme pages

`ArtistPoster.tsx` and `16-artist.css` pair the credited portrait or letter tile with the dedicated stream, local time, Keep and genuine station-supplied track text. The small signal animation indicates playback state and respects reduced motion. Style tickets and genre links open the corresponding skies.

When `app/services/artist/artistPage.server.ts` finds related stations in the home catalog, the page shows the live total and a scrollable list with station name, artwork, country and play/pause. Related stations come from matching music families in the offline labels. The dedicated route stops are excluded from that list. The row uses the shared player and queues the other related stations. Wide screens place the listening section next to the Keeper's labelled notebook. Phones stack them and swipe through the related artists.

### 1.7 Genre skies

`GenreSky.tsx` and `17-genre.css` render the compact 24-hour dial, with station markers only when coordinates are present. Hour bands and available subgenres filter the list and playback pool. The title and dial sit beside each other at wide widths. The station browser scrolls beside Other skies. On phones the dial sits below the heading and both selectors swipe horizontally.

`app/services/genre/genrePage.server.ts` combines the home pool and its offline family labels, handpicked stations, and exact tag results from `subgenres.server.ts`. A subgenre is shown only when at least one matching station passed Radio Browser's last check. Counts cover the available page pool and may change. A directory check is evidence of availability at the time of the check. It does not guarantee a stream starts for every listener.

## 2. The Keeper

The character, one voice, no chatter. Bible: `docs/KEEPER_CHARACTER.md`.

- **Character.** A dry, kind border clerk with pixel-art headphones and a radar for a face. First person, short, warm. Never "the station says", never "AI", no emoji, no exclamation spam. Sprites: `public/keeper/*.webp` (idle, searching, found, listening, speaking, chill, plus scenes: passport, atlas, control, explore, travel, nextstop) and `ticket-keeper.png`.
- **All fixed copy** is in `app/components/keeper/keeperVoice.ts` (`VOICE`). Home, desk, About steps and the first-visit card all read it. Change words there.
- **States** (`keeperState.ts`): `idle`, `listening`, `thinking`, `speaking`, `sleeping`, `delight`. Local hour sets his mood (drowsy, bright, awake, warm), not his state. He sleeps in the deep local night (00:00 to 04:59) with nothing playing. Rendered by `Keeper.tsx`.
- **Where he lives.** `KeeperHost` (root, beside the dock) mounts a floating, draggable figure (`KeeperFloat`) and one sheet (`KeeperSheet`). The sheet is **the counter** (`KeeperCounter.tsx`, worn by the desk's "Ask the desk" card too): one line at a time, where it came from first (`Provenance`: "Out of my notebook" or "Sent by the station"), at most **three next moves** chosen by the pure `keeperMoves()` (`keeperMoves.ts`, tested) and a quiet field pinned at the bottom (never auto-focused). The header is the handle (48px figure, "The keeper / City · hour", **The desk →**, Close); rests: content height (62% of the room), tall (all of it, also when the field is focused), closed (`snapRest`). Everything the old tabs and footer held is a move: `What's playing?` (on-air attachment), `Who's this station?` (the file), `More like this` (three stations to board), `Send a friend a ticket ↗`, `Quiet, please` / `Speak up again` (hush, stored as `elsewhere.keeper.hush`). A murmur opens the sheet on the line he just said; the home's "Ask me about X" opens it already asked (`openSheet({line|ask})`). Topics already read this visit are answered from the notebook log instantly; "A few facts" grows the person's answer in place. Offline, rate-limited and flag-off each have their own line and only the moves that still work. He reads the Room and never touches playback.
- **Roaming (960px and wider).** `KeeperRoam` (mounted by `KeeperHost`) walks him between anchors: any element with `data-keeper-anchor="name"` (`keeperAnchor(name)`). Pages steer him through the keeper store: `goTo(anchor, { pose, line, sub, source, actions })`, `roamSay`, `roamQuiet`, `poke`, and `useKeeperRoamStops(stops)` for where he wanders when idle (9s quiet, only to anchors in view, never away from a bubble with a choice). He stands on top of a card (inside its top corner if it is tall and against the header, under it if it is short), faces the way he walks, bobs, hops when poked ("Poke the keeper"), and talks in a bubble (up to two actions; `source` shows the station/notebook tag). Lines asked for are read out (`role="status"`, polite); idle wander lines and murmurs are shown, not announced. Hushed, he still walks but says nothing. He measures on anchor change, resize, scroll and ResizeObserver, at most once a frame; no poll. Poses are the clean sprites only: idle, listening, speaking, searching, found, travel. He sits under the header and dock in the stack. Reduced motion: he jumps, no wiggle. While he roams the edge float steps aside; below 960px the float is unchanged. Geometry and the state machine are pure and tested (`keeperRoamModel.ts`). Demo (dev server only, `import.meta.env.DEV`): `?roam=demo` tags the current desk and home cards at runtime (`keeperRoamDemo.ts`); `?roam=off` clears it.
- **Unasked lines** (`keeperMurmur.ts`, `useKeeperMurmurs.ts`). On landing ("Landed in Lagos. Papers in order."), on stamping, on an hour hop ("Off we go: somewhere it's morning."). While a station plays he reads up, then speaks one line about every 34 seconds (first at 7s, at most 8 per station), alternating local lines (hour, offset, stay time, language) with grounded facts. He stops when the sheet opens, the tab is hidden, or he is hushed.
- **Questions.** `KEEPER_ASK_ENABLED` must be on (public flag, read in the root loader). Flow:
  1. `POST /api/keeper/route` classifies the question into an intent (`artist`, `track`, `language`, `city`, `station`, `hour_hop`, `off_topic`, `unknown`).
  2. Routing goes to **Jev** (TypeSafe System One, `app/services/keeper/jev.server.ts`) with a 1.2s race (`Promise.race`). If there is no `TYPESAFE_API_KEY`, Jev is slow, fails, or is under 0.35 confidence, the keyword rules in `keeperIntent.ts` (`ruleClassify`) decide.
  3. `POST /api/keeper/ask` answers. Station, track, language and city questions are answered from the facts the sheet sends (`answerLocally` in `keeperFacts.ts`), no model. Grounded prose goes to a model with a strict system prompt (max about 60 words, answer only from FACTS). `answerIsGrounded` and `validateKeeperAnswer` reject airplay claims and unmatched quotes.
  4. **Knowledge mode**: a named artist, genre or place ("Who is Ilayaraja?") is answered from a Wikipedia snippet at once (User-Agent set, 10-minute cache), labelled as his notebook. The model is used only when there is no snippet (Gemini directly, then the gateway chain, 4.5s). Aliases in `keeperAliases.ts`.
  5. `POST /api/keeper/fact` gives one grounded fact for the murmurs and "Worth knowing" (Wikipedia snippet, model picks the vivid sentence, numbers must be in the snippet; own rate bucket; 30-minute cache).
- **Limits.** Body max 8 KB, question max 200 characters, 20 questions per hour per client (in-memory token bucket, `rateLimit.server.ts`, a soft limit on serverless). Every route returns 404 `keeper_off` with the flag off.
- **Honesty.** `track` and `artist` answers come only from the stream's own title (cleaned by `cleanTrackLine` in `app/services/keeper/cleanTitle.ts`). No title means "the station sends no titles". Knowledge answers carry the notebook label.
- **Anonymous counters** (`app/utils/usage.ts`, `POST /api/usage`): `keeper_open`, `keeper_ask`, `desk_view`, `station_share`, `tune_join`, `ticket_open`, `ticket_share`, `ticket_copy`, `ticket_save`. A name only (plus `source: ticket|link` on `tune_join`), one log line each.

## 3. Playing radio

- **One audio element.** `GlobalAudioBridge` in `app/root.tsx` owns the only `<audio>`. `app/state/playerStore.ts` owns queue, now playing and play/pause. Search, filters and overlays never call `stop()`.
- **Dock** (`app/components/PlayerDock.tsx`, `05-dock.css`): fixed transport at the bottom: art or Elsewhere mark, cleaned track line, prev, play disc, next, heart, Passport. The play disc is also the stamp: the red heart grows over 60 seconds and slams when the stamp lands (`.ew-stamp-disc`).
- **Recovery and probing.** A dead stream retries, then skips (`app/utils/playbackRecovery.ts`). The visible shelf is probed in parallel (`/api/stations/probe`, at most 8 targets a call, first 36 rows, 2.2s per host, `useShelfProbe.ts`). Probe-ahead picks a live HTTPS signal before skipping (`probeAhead.ts`). Confirmed-down and HTTP-only streams are hidden from lists. A system pause (phone call, Bluetooth) stops the state instead of leaving it "playing".
- **Speakers (Google Cast)** (`CastBridge.tsx`, `CastButton.tsx`, `state/castStore.ts`, `utils/castMedia.ts`): in Chrome on desktop and Android, when a Google speaker or Chromecast is on the network, a speaker button sits in the dock beside play. It opens Chrome's own speaker picker; Google's Default Media Receiver plays the station (no app of ours on the speaker). The speaker gets the stream (HTTP upgraded to HTTPS, as the page does), a MIME type from the codec, the station's name as the title, `Elsewhere · <place>` as the line over it, and Elsewhere's TV card from `/cast-art/<uuid>.png` (`routes/cast-art.$uuid.ts`, `services/cast/`): 1280×720, one centred column 500px wide in the top two thirds (the receiver lays the picture full screen, puts its label top left, its title and progress bar along the bottom and repeats the picture as a square thumbnail top right): the ELSEWHERE wordmark, the gold ring with the station's logo on a paper tile (or the wax seal when it has none), the station's name (non-Latin scripts shaped like the ticket's) and the place, short (`DUBAI · UAE`, never cut mid-word). Logos are fetched only from public HTTPS hosts, PNG or JPEG by their bytes. A failure redirects to `/icons/artwork-512.png` with `no-store`, and the phone fetches the card (up to 4 s) before sending the station, so the TV finds it already drawn. No clock or song is printed: the Default Media Receiver can't change them while it plays. A registered receiver (Styled or Custom, US$5 Google Cast developer fee) would replace the "Default Media Receiver" label with Elsewhere's name; only a Custom receiver could show the live song. While a speaker has the room the page's `<audio>` stays empty and the dock's play intent drives the speaker: Play, Pause, Next and Stop go to it; a pause from the speaker or the Google Home app comes back into the dock; the place line reads `ON <speaker> · <city>`. Bare-IP HTTP streams and .pls/.m3u list files are refused with a toast; a station the speaker can't start in 20 seconds gets "<speaker> couldn't play this station". Disconnecting leaves the station paused on this device. The SDK (gstatic) is fetched only in browsers that can cast; Safari and iOS never see the button.
- **Now-playing** (`/api/now-playing`): reads ICY metadata (max 3 blocks, 8s, private hosts blocked). Double-encoded titles are repaired only when the result is clean UTF-8 (`repairMojibake.ts`). One poller, in the dock; others read `nowPlayingMetadataStore`.
- **Track facts** (`/api/now-playing-trivia`): two calls per track: `source=free` (one cached MusicBrainz resolution, then Cover Art Archive, iTunes, Wikipedia) then `source=ai`. See `docs/AI_PIPELINE.md`. Filed into the Room and shown in the desk's file.
- **The Room** (`app/state/roomStore.ts`, `hooks/useRoom.ts`): one object keyed to the station on the air: city, caption, signal, plate, dossier. The dock is the only writer. A new station replaces it on the next frame, so a leftover caption cannot sit under a new city. The caption is an honest template first, then `/api/ai/dispatch` may replace it (cached 30 minutes).
- **Media session** (`app/root.tsx`, fields from `app/utils/mediaSessionMetadata.ts`): lock-screen and headset controls. When the station sends a real song (cleaned by `cleanTrack`, never invented; jingles, ads and the station's own name don't count), the lock screen shows the song, artist and station, with the track's cover from the Room (`room.plate`, https only). Otherwise it shows the station, its country and the round mark (`/icons/artwork-512.png`).
- **Sleep timer** (deck, `useSleepTimer.ts`, `sleepTimerStore.ts`): Off, 15, 30 or 60 minutes. The last 30 seconds fade, then it pauses and puts the volume back. Pausing ends it. The dock's LIVE line shows `SLEEP 23M` while it runs. Not persisted. iPhones ignore page volume, so there it only pauses. No wake lock.
- **AirPlay** (dock row beside the heart, `useAirPlay.ts`, `.rp-dock-airplay`): the `<audio>` carries `x-webkit-airplay="allow"`; the button shows only when Safari reports a speaker, and opens Safari's own speaker list. Same 44px quiet icon as the Cast button.
- **Keys** (`app/hooks/usePlayerKeys.ts`, wired in the dock): while a station is on, Space plays or pauses, the side arrows change station and M mutes (the LIVE line shows `MUTED`). Nothing fires while typing, with Cmd/Ctrl/Alt held, inside sliders, lists, tabs or dialogs, or (for Space) on a focused button or link.
- **Tab title** changes to "Elsewhere — still elsewhere" while the tab is hidden.
- **Restore.** A reload restores the last station, paused. Nothing autoplays; browsers block it.

## 4. Passport and stamps

- **Save .m3u** beside KEPT SIGNALS in the passport downloads `elsewhere-kept-stations.m3u` (`app/utils/keptStationsFile.ts`): each kept station's name, place and https or http stream, for VLC and other radio players.

- 60 seconds of continuous play stamps the city (`JourneyBridge.tsx`). The INKED toast files through the one toast channel (`playerNoticeStore`, `ToastChannel.tsx`) and taps through to the book.
- Stamps (up to 100), kept signals (hearts), played ids, a traveller number and member-since date live in `localStorage["radio-passport-journey"]` (`journeyStore.ts`). The Keeper says "Stamped. Lagos is in your passport now."
- No streaks. No score. No sync: the book lives in this browser only.

## 5. Tickets and sharing

Docs: `docs/TICKETS.md`. Every share control (header square, desk pass stub, Keeper sheet "Ticket") opens the **Your ticket** sheet (`TicketSheet.tsx`, `ticketStore.ts`, CSS `12-share.css`). Actions: Send this ticket (`navigator.share` with the PNG as a file when allowed, else the link, else clipboard), Copy link, Save image.
- **Image** `GET /ticket/<uuid>.png` (1200x630) and `?format=story` (1080x1350). satori lays it out, `@resvg/resvg-js` rasterises (`app/services/ticket/renderTicket.server.tsx`). Fonts Newsreader and Azeret Mono are fetched from our own origin (`public/fonts/ticket/`); other scripts fetch Noto subsets on demand with a 2.5s timeout. Any failure returns 302 to `/elsewhere-og.jpg`, so link previews never break. Only fields we have are printed.
- **Link** `/t/<uuid>`: per-station `og:title`, a timeless description in the Keeper's voice, `og:image` = the ticket, `twitter:card` large image. The root drops its house card on routes whose `handle` says `socialCard: true`. A person is handed on to `/?tune=<uuid>&from=ticket`.
- **Arrival** (`TuneBridge.tsx`): "A friend sent you a ticket" card and Land here. Audio starts only on the tap. `/?tune=<uuid>` still works for older links. Lookup: `GET /api/station?uuid=` (`services/station/lookup.server.ts`).
- Words: `ticketVoice.ts`. The preview never claims anything is on air.

## 6. The secret trail

A small misplaced hour mark on the desk sky starts a three-step trail: name the hour there, open the Atlas, open the passport, then `/secret-room` (a short story and a yes or not-tonight question about making an app; the answer stays on the device). Code: `SecretTrail.tsx`, `TrailWhisper.tsx`, `app/state/secretTrail.ts` (`localStorage["elsewhere-secret-trail-v1"]`), `secret-room.tsx`. The room is `noindex`.

## 7. The room's light (environment)

Full detail: `docs/ENVIRONMENT_LIGHT.md`. One fixed layer of foliage light driven by the hour. Not to be confused with `docs/ENVIRONMENT.md`, which is about environment variables.
- Code: `app/components/env/EnvLayer.tsx` and `envModel.ts`, store `app/state/envStore.ts`, CSS `app/styles/15-env.css`, sprites `public/env/{fleck,shade}-{near,far}.webp` baked by `node scripts/gen-foliage.mjs` (our own drawing; no third-party art).
- **Hour source:** the home's gate, else the home sky's city, else the playing station's solar hour, else the listener's own (refreshed every 5 minutes).
- **Colour and shape by hour** (`.ew-env[data-hour]`): angle, stretch, offset, softness and colour change together for dawn, midday, dusk, night. Colours are `--ew-hour-*`. Night room shows warm flecks, Day room shows shade on paper.
- **Desktop:** the layer is clipped to the sky panel (`.ew-sky`), so the rest of the room stays black. **Phones:** one sprite layer, between the header and the dock, feathered at the edges.
- **Landing:** on every load the light starts a half-turn behind and sweeps once, smoothly, about 6 seconds, into the real hour, brightest at the start, then settles. A change of hour transitions over 2.6 to 4.7s and sends one gust (damped sway). A new page or station stirs a softer gust.
- **Gyro parallax** on phones (near leaves move more than far). iOS asks permission, requested on the first tap; if refused, nothing happens.
- **Reduced motion:** no drift, no gust, no landing sweep; hour changes become a 1.2s ease. A room swap is a cut. A hidden tab pauses it. Save-data or reduced-data hides the sprites.
- **Budget:** `--env-peak` at most 0.10 per hour (tested in `tests/unit/env.test.ts`).

## 8. Rooms: Night and Day

The Night/Day toggle (`AtmospherePin.tsx`, `atmosphereStore.ts`, `app/utils/atmosphere.ts`) sets `data-atmosphere` on `<html>`. Night is the default; Day is a morning-edition paper palette. It does not follow the OS clock or `prefers-color-scheme`, and is stored as `localStorage["elsewhere-atmosphere"]`. A boot script in the document head applies it before paint. A swap is a cut (transitions are suspended for the swap). Not the same as the Night hour chip.

## 9. Brand, icons, PWA

- Manifest `public/manifest.json`: standalone, portrait or landscape, ink background. App icon shortcuts (long-press the installed icon): Surprise me (`/?surprise=1`, the home takes one Surprise turn and drops the word from the address), Last station (`/listen`), Passport (`/?passport=1`). Icons in `public/icons/`: `icon-192`, `icon-512` (any), `maskable-192`, `maskable-512`, `apple-touch-icon` (180), `favicon-32`, `favicon-48`, `artwork-512` (media session).
- Tab icon: `/elsewhere-favicon.svg`, plus PNG fallbacks; `/favicon.ico` redirects to the SVG. The mark is the round seal (foil ring, lacquer disc), transparent, with no black square.
- Social card default: `public/elsewhere-og.jpg`, rendered from `scripts/og-still.html` by `scripts/render-og.mjs`.
- Header Passport (`SiteBar.tsx`, CSS end of `14-home.css`): the word and count on wider screens; at 560px and under, a 44px square book icon with the count in its corner, like Share and "?".
- Wordmark component: `SignalMark.tsx`. Brand constants: `app/constants/brand.ts`.
- 404 wallpaper `public/FTS.jpeg` must stay (used in `07-components-b.css`).

## 10. Error and edge surfaces

- **404 and route errors** render inside the standard Shell (site bar, dock, band, Keeper stay), so audio keeps playing. 404 says "That room is not on the map." with the FTS wallpaper. Other errors show a message, Back to Elsewhere and Reload, with technical details when there is a stack.
- **Shell scroll guard** (`Shell` in `app/root.tsx`): the home and desk are fixed-height shells with the site bar on top. On iOS the keyboard or a focus jump can slide the shell up. When nothing is being typed into, the guard resets `window.scrollY` and the frame's `scrollTop` to 0 on pageshow, scroll, focusout and visual viewport resize.
- **Passage bar:** a foil hairline sweeps the top while a route loads.
- **Empty and failed states** always name a next step (Surprise, Atlas, Clear search, Retry). Contract: `SURFACE_CONNECTIONS` in `productFlow.ts`.

## 11. Design system

- Tokens are `--ew-*` in `app/styles/01-tokens-base.css` (Night on `:root`, Day on `:root[data-atmosphere="day"]`). Full list and rules: `docs/DESIGN_SPECS.md`.
- Type: Newsreader (display, italic), Schibsted Grotesk (UI), Azeret Mono (telemetry). Loaded from Google Fonts in `root.tsx`.
- Square: no rounded corners on controls. Remaining radii are 2px hairline details and 50% or 999px on dots and discs.
- Primitives: `Button`, `ButtonLink`, `Chip`, `Eyebrow`, `Row`, `Sheet` in `app/components/ui/`.
- **Claude Design System artifact** (private): https://claude.ai/artifact/KKCEZDJp8YyEuvQhSjaJEg, currently v21. It does **not** yet cover the home Departures Hall, tickets, the environment light or the How-it-works card. Refreshing it is on the roadmap.

### 10.1 Admin console and visitor counters

- `/admin` (`app/routes/admin.tsx`) is a private console. It answers 404 to everyone except a dev machine on localhost and a browser that opened `/admin?key=<ADMIN_KEY>` once (that sets a 30-day httpOnly cookie scoped to `/admin` and redirects to the clean URL). With no `ADMIN_KEY` on the server the live site always answers 404. The key is in the local `.env` and the Cloudflare Worker secrets; never in a link you share. It stands alone, without the site bar, dock, Keeper, app banner or phone band. Five sections, kept in the address as `?tab=`: **Overview** (visits, stations started, stamps and tickets sent, each against the period before; visits by day, tap a bar to read it; a few facts), **Visitors** (sources, countries from `cf-ipcountry`, pages), **Journey** (opened → started a station → stamp → Keeper → ticket → friend arrived, trails, Desk recommendations), **Streams** (station check and flagged stations) and **System** (Keeper router tester, switches and keys as yes/no only, ticket preview, what is counted). On phones the sections are a bar at the bottom. Ranges are 7/30/90 days or everything kept (400 days); the comparison appears only when counting covers the whole period before. It also links to Cloudflare Web Analytics, which counts differently, so its numbers will not match.
- Counters (`app/services/admin/counters.server.ts`, `app/components/usage/PageViewBridge.tsx`, `app/utils/usage.ts`): anonymous, cookie-free. One `pageview` per route change (bucket: home, desk, about, ticket, other; never the URL) and one `visit` per browser per day (a date flag in localStorage, no id, no IP). Honours Do Not Track. Stored in Upstash Redis / Vercel KV when `KV_REST_API_URL` + `KV_REST_API_TOKEN` (or `UPSTASH_REDIS_REST_URL` + `_TOKEN`) are set, else a local file `.data/counters.json` on a dev machine, else nothing. To see the live site's visitors in the local admin, connect a store to the Vercel project and put the same REST URL and token in the local `.env`.

## 12. API routes

| Route | Method | What it does |
|---|---|---|
| `/api/ai/interpret` | POST | A sentence to place, tags and `wantsMix`. Heuristics gateway or Gemini |
| `/api/ai/dispatch` | POST | A place caption from station, ICY and local hour; template fallback |
| `/api/ai/recommend` | GET, POST | The world mix (`SceneDescriptor`) behind Surprise; `USE_MOCK=true` returns a bundled one |
| `/api/radio-catalog` | GET | Catalog search over Radio Browser (name, tag, language, country, state) |
| `/api/stations/probe` | POST | Live-probe up to 8 stations; returns status and latency |
| `/api/station` | GET | One station by directory uuid, for shared links |
| `/api/now-playing` | GET | ICY metadata for a stream |
| `/api/now-playing-trivia` | GET | Facts and artwork for a track: `source=free` then `source=ai` |
| `/api/keeper/route` | POST | Classify a keeper question (Jev, rules fallback). Dark unless `KEEPER_ASK_ENABLED` |
| `/api/keeper/ask` | POST | A grounded Keeper answer. Dark unless `KEEPER_ASK_ENABLED` |
| `/api/keeper/fact` | POST | One grounded fact for murmurs. Dark unless `KEEPER_ASK_ENABLED` |
| `/api/usage` | POST | One anonymous counter line per beacon |
| `/api/atlas/expand` | GET | Catalog graph view (`kind=country\|language\|station`). No client caller |
| `/api/node-artwork` | GET | Wikipedia portrait for an artist, film or place. No client caller |
| `/ticket/<uuid>.png` | GET | The ticket image |
| `/favicon.ico` | GET | Redirect to the SVG favicon |

API responses carry permissive CORS headers (`vercel.json`).

## 13. State stores (`app/state/`)

Small Zustand-like stores from `app/utils/zustand-lite.ts`.

| Store | Holds | Persisted |
|---|---|---|
| `playerStore` | queue, now playing, play state, last track per station | yes, `player-store` |
| `roomStore` | the Room for the station on the air | no |
| `tripsStore` | user-made trips (named station groups) | yes, `elsewhere-trips` |
| `journeyStore` | stamps, kept signals, played ids, traveller number | yes, `radio-passport-journey` |
| `keeperStore` | sheet open, murmur, fact log, landed times, hush | hush only (`elsewhere.keeper.hush`) |
| `atmosphereStore` | night or day | yes, `elsewhere-atmosphere` |
| `envStore` | the hour the home is showing | no |
| `ticketStore` | the one ticket sheet | no |
| `playerNoticeStore` | the one toast (stream errors, INKED) | no |
| `castStore` | speaker status and name (Google Cast); CastBridge writes it | no |
| `stationAvailabilityStore` | probe results, honest availability | yes, `station-availability` |
| `nowPlayingMetadataStore` | shared ICY metadata from the dock poller | no |
| `stationInsightsStore` | selection for the station details sheet | no |
| `dispatchStore` | cached place dispatches | no |
| `secretTrail` | the secret trail stage | yes, `elsewhere-secret-trail-v1` |
| `favoriteSnapshot` | helper to resolve kept stations | n/a |
| `uiStore` | small UI flags | no |

## 14. Catalog and AI

- Catalog: Radio Browser (`app/utils/radioBrowser.ts`, `services/radioBrowser/catalogSnapshot.ts`). Some streams fail CORS or mixed content; that is the real catalog.
- AI is used for: interpreting a typed sentence, the world mix, place captions, track facts, and Keeper prose. Never for playback. Providers and order: `docs/AI_PIPELINE.md`. Local dev uses the Heuristics gateway (DeepSeek V4 Flash). Production uses Gemini 2.5 Flash.

## 15. Tooling

`scripts/`: `ship.mjs` (deploy), `gen-foliage.mjs`, `render-og.mjs` and `og-still.html`, `sync-skills.mjs`, `verify-desktop.mjs` and `verify-board-sheet.mjs` (Playwright screenshots), `build_intent_vocabulary.py` and `generate_rag_catalogue.py` (intent vocabulary and RAG catalogue). Unit tests: `tests/unit` (Vitest). See `docs/TESTING_GUIDE.md`.

### Station named for someone (the desk and the sheet)
- `keeperSubject.ts` strips the usual radio words from a station name ("Mohanlal hits" → "Mohanlal"). `POST /api/keeper/subject` asks Wikipedia: the article title must match and its one-line description must say person or group (actor, singer, composer, band…). Only then the desk shows a "Tell me about X" chip (`useStationSubject`).
- The answer is the article's opening lines, labelled as the Keeper's notebook, with "The station's name points to X. I can't say what's on air." (never claims it is playing), a small Wikimedia portrait that links to the article, and a "A few facts about X" follow-up: up to three sentences lifted verbatim from the article (numbers, awards, firsts); no model between.

### The hour at a station
- `stationLocalDate` (`app/utils/localTime.ts`) is the one source of a station's local clock: a country that keeps a single clock (`app/utils/countryClock.ts`: India, Germany, Japan… with half hours and daylight saving, via Intl) gives its real time even when the stream sent no coordinates; otherwise the sun at the station's longitude; otherwise nothing. Countries spanning zones (US, Russia, Brazil, Canada, Australia, Indonesia, Mexico, Portugal, Spain, Chile) are never guessed from the country; departure rows alone borrow the country's centre as a rough hour.
