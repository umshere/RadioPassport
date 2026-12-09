# App design direction: The Night Register

Saved 2026-12-08 as written by Astra (gpt-6.2-astra via Codex), local file paths trimmed. Claims are not all verified.

# The Night Register

Build Elsewhere around a **pocket register of places on air**. Open it and you can read across the world in one glance. Each entry has a flag, a place, its local time where known, and a station you can hear. The pleasure is in the alignment down the page: clocks agree, cities differ, one signal is yours. Give the band artwork one deliberate appearance, like a photograph tipped into the cover.

**Navigation.** Three bottom destinations with line icons and labels: **Hall, Atlas, Passport**. Once a station is selected, a 64dp player sits immediately above them. Its single red wax seal controls playback. Tap the station name or the up chevron to open the Desk. Browsing preserves audio, scroll position and filters.

## Six screens, top to bottom

1. **Hall · the open register.** A compact Elsewhere wordmark and Search sit above a shallow, full-width band print. Crop the musicians into the left half; set *You are not here* in the dark right margin. Below, four equal hour tabs: Dawn, Midday, Dusk, Night. Show three departures before the first scroll. Each 72dp row reads flag and city first, station beneath, local clock aligned right. A small **Listen** action starts audio in place. Below the fold, ruled sections lead to **Mostly music**, **Voices**, **Genres** and **Made for one artist**.

2. **Atlas · the place index.** Title, search field, then an alphabetical country register. A country row has a small rectangular flag, a readable short name and a right-aligned catalog count labelled “stations.” Selecting a country opens its register under a pinned country heading. Group stations by reported city; place the clock once beside the city heading. Stations lacking a city sit under “Elsewhere in Germany,” for example. Open the keyboard only when Search is tapped.

3. **Category · the listening file.** Back, category name in Newsreader italic, then an identifying plate: record-label geometry for a genre, a credited portrait or letter tile for an artist. Under **Electronic**, show available subgenres such as Trance as selectable tabs. Under an artist, lead with the dedicated station, then named, playable related stations and the reason each belongs. End with adjacent categories. Counts describe the catalog; teal appears only against a confirmed live signal.

4. **Desk · the station unfolded.** Collapse chevron, flag and place, large local clock, then the station’s own artwork and name. Under **Sent by the station**, show its current ICY text verbatim or “This station hasn’t sent a title.” Keep the red transport seal under the thumb, beside Cast and sleep timer. Below it, show one related station with its match reason, then **Keeper’s notebook** and **Send a ticket**. Clear old metadata immediately on retune.

5. **Passport · listening history.** Passport title, then **Stamps / Kept / Trips** tabs. Stamps form a dated ledger. Each impression carries the place, station and listening date; it lands after 60 continuous seconds of listening. Kept shows saved signals. Trips opens named groups. An empty passport reads *Your first city lands here after a minute of listening*, with **Open Hall** below.

6. **Station slip · contextual sheet.** Open from any station’s visible ellipsis or by long press. A square-edged sheet rises over the current register: Close, station mark, full name, flag and place, reported language and format, then **Listen**, **Keep**, **Add to trip**, **Send ticket**. Opening the slip leaves the current signal playing.

## Motion and touch

| Trigger | Movement and Compose implementation |
|---|---|
| Tap destination or hour | Crossfade register contents, 140ms linear, `AnimatedContent`. Keep player fixed. |
| Open country, category or Desk | Flag, category plate or player artwork travels to its matching header, 280ms `FastOutSlowInEasing`, `SharedTransitionLayout` + `sharedElement`. Back or visible chevron reverses in 220ms. [Compose shared elements](https://developer.android.com/develop/ui/compose/animation/shared-elements) |
| Swipe between subgenres or Passport tabs | Page follows finger; release settles in 200ms ease-out. Tapping the labelled tab performs the same move. Use `HorizontalPager` with a tween snap. [Compose pager](https://developer.android.com/develop/ui/compose/layouts/pager) |
| Hold station or tap ellipsis | `combinedClickable` opens the slip. Translate from bottom in 240ms ease-out; scrim fades with travel. Drag down, tap Close or Back to dismiss in 180ms ease-in. Use `anchoredDraggable` with two anchors. |
| Stamp earned | Impression settles from 1.08× to 1× over 150ms ease-out with one light haptic. Use `Animatable` and `graphicsLayer`. |

Use bone Schibsted text on black leather, gold hairlines, Newsreader italic for human words and Azeret Mono for clocks. Give actions 48dp targets. Omit clocks without trustworthy location and timezone data. On mid-range phones, pre-size the band bitmap, animate only one shared image and update clocks by the minute. With motion disabled, cut directly to each end state.

**Remove** the boxed letter-by-letter city names, competing Tour/Guide/Ask buttons, inline tour card, background silhouettes behind station text, repeated Atlas doors and header passport counter. Keep the Keeper at the Desk, where the listener has a place to ask about.
