# Elsewhere — Independent product review

**Verdict:** Elsewhere has a genuinely distinctive identity. Its biggest opportunity is turning the experience of finding a remarkable station into something people return to daily and send to friends.

The strongest positioning is **“Hear what somewhere else sounds like right now.”** Every major feature should reinforce that promise.

Reviewed the current checkout at `3e9a692`, including Android 1.3.3 code and web routes. This is a read-only source review. No builds, device testing or live analytics were performed. Impact estimates are hypotheses.

## 1. Honest assessment

### Five strengths to protect

| Strength | Why it matters | Evidence |
|---|---|---|
| **Time-based listening** | Breakfast in another country is a compelling reason to open a radio app. | `PlaceHourShortcuts.kt`, `HomeSky.tsx` |
| **Passport stamps** | A personal listening history gives the product emotional value without artificial competition. | `PassportScreen.kt`, `journeyStore.ts` |
| **Distinct visual identity** | The Keeper, wax seal, artwork and changing atmosphere make Elsewhere recognizable in screenshots. | `AuroraBackdrop.kt`, `InkStamp.kt`, `keeperVoice.ts` |
| **Honest metadata** | Separating broadcaster information from the Keeper's commentary builds trust. | `DeskOnAir.tsx`, `cleanTitle.ts` |
| **Playback foundation** | Background playback, Cast, Android Auto, sleep timer, regional stations and recovery already provide substantial everyday utility. | `ElsewherePlaybackService.kt`, `AndroidAutoBrowseTree.kt`, `playbackRecovery.ts` |

### Five weaknesses to fix

| Priority | Weakness | Evidence |
|---|---|---|
| **P0** | **Some shared stations cannot reach their recipient.** Android generates IDs such as `ew-curated-air-malayalam-thiruvananthapuram`. Web ticket lookup accepts only standard UUIDs. | `CuratedStations.kt:15`, `lookup.server.ts:7`, `t.$uuid.tsx:20` |
| **P0** | Android sends plain text and immediately tunes incoming tickets. Web provides illustrated tickets and explicit listening consent. | `MainActivity.kt:149`, `ElsewhereViewModel.kt:425–449`, `TicketSheet.tsx` |
| **P1** | The full-screen swipe player lacks pause, Keep and Share. Its default queue filters to Dawn regardless of the listener's current hour choice. | `SwipePlayerScreen.kt:114–199`, `SwipeQueue.kt:18–25` |
| **P1** | Local-time accuracy varies across platforms. Android approximates multi-zone locations by longitude. Web can use rounded solar offsets. This undermines the central promise. | `StationTimeZone.kt`, `localTime.ts` |
| **P1** | Listening measurement can overstate success. Cast buffering becomes LIVE and advances stamps. Web `tune_join` counts a tap before confirmed audio. | `CastController.kt:128`, `RadioPlayerController.kt:356–365,499`, `TuneBridge.tsx:74` |

## 2. Ten features to add, ranked

Effort estimates are relative. S is a small change, M is a multi-day feature, L requires broader engineering.

| Rank | Feature and retention or sharing benefit | Builds on | Effort | Main risk |
|---|---|---|---|---|
| 1 | **Universal illustrated tickets.** Every station gets a working link, image preview, explicit Listen live and a return-ticket action. | `TicketSheet.tsx`, `renderTicket.server.tsx`, `MainActivity.kt` | M | Station identity and incompatible share targets |
| 2 | **A complete swipe player.** Pause, Keep, Share, retry and persistent context-aware queues. Makes casual listening effortless. | `SwipePlayerScreen.kt`, `SwipeQueue.kt` | M | Excessive stream switching and data consumption |
| 3 | **Personal radio routines.** Pin “Breakfast in Kerala” or “Tokyo after dark” to the Hall. Give returning listeners an immediate destination. | `PlaceHourShortcuts.kt`, `LibraryStore.kt` | M | Incorrect clocks or stale selections |
| 4 | **Smarter stream recovery.** Prefer verified alternate feeds of the same broadcaster, offer lower-bitrate options, and explain station changes. | `StationRanking.kt`, `StreamHealthTracker.kt` | L | Incorrectly pairing different programmes |
| 5 | **Where else is this sound?** Follow Malayalam, jazz or trance across countries, with a visible reason for each match. | `vocabulary.json`, `Vocabulary.kt`, `genrePage.server.ts` | M | Inconsistent station tags |
| 6 | **First-listen onboarding.** Offer three immediate choices — somewhere nearby, somewhere waking up, surprise me. Defer notification permission until relevant. | `HallScreen.kt`, `MainActivity.kt:45` | S | Adding friction before sound |
| 7 | **Shareable Trips.** Bring web Trips to Android and let listeners send a small collection of stations someone else can save. | `tripsStore.ts`, `LibraryStore.kt` | M | Broken stations and unwanted disclosure |
| 8 | **Portable, offline Passport.** Browse saved stations and stamps offline, export/import them, and restore the previous listening context when connected. | `StampStore.kt`, `LibraryStore.kt`, `journeyStore.ts` | M | Import conflicts and privacy |
| 9 | **Everyday listening controls.** Android home-screen widget, recent stations in Auto, optional Wear remote and reliable Cast sleep handoff. | `AndroidAutoBrowseTree.kt`, `SleepTimer.kt`, `CastController.kt` | L | Device fragmentation and lifecycle failures |
| 10 | **My listening month.** A locally generated illustrated journey covering places, hours and favourite stations. Share selected highlights. | `StampStore.kt`, `InkStamp.kt`, ticket renderer | M | Sparse histories and misleading statistics |

**Important distinction:** Resume, sleep timer, Cast, Android Auto browsing, swipe playback and place-hour shortcuts already exist in this checkout. Several entries in `docs/IDEAS.md` are behind the implementation. Extend these features and verify them on real hardware.

Offline access should cover the library and Passport. Live broadcasts still require connectivity.

## 3. Five viral moments

| Moment | Share artifact | Loop | Effort | Expected impact |
|---|---|---|---|---|
| **“I'm listening to Kochi right now.”** | Illustrated ticket showing city, station and verified local time | Friend listens → sends a station back | S–M | Very high |
| **“Guess where I am.”** | Mystery ticket that initially conceals the location | Friend listens → reveals city → challenges someone else | M | Very high |
| **“It's morning back home.”** | Two-clock postcard with a live hometown station | Family member opens → saves → sends their own city | M | High |
| **“Follow midnight.”** | New Year's live world itinerary with tested stations | Recipient joins → shares the next city approaching midnight | M | High, seasonal |
| **“My month elsewhere.”** | Vertical illustrated Passport story | Friends open featured stations → accumulate their own journeys | M | High, recurring |

**Most underused assets:** The existing web Card and Story ticket formats, stamp animation, artist artwork and station-specific links. Surface sharing immediately after a meaningful listening moment. Keep it optional and dismissible.

## 4. Android one-handed UX audit

The bottom navigation and persistent mini player are good foundations. Too many subsequent actions require reaching upward.

| Screen | Problem | Concrete fix |
|---|---|---|
| Hall | Search and Settings occupy the upper-right corner. | Add a reachable search entry above the bottom navigation. Keep the header shortcuts. |
| Mini player | Artwork opens swipe mode, text opens Desk, and an upward gesture opens swipe mode. Previous/Next use 44dp controls. | Make opening behaviour predictable, expose a labelled swipe-mode control, and use 48dp targets. |
| Desk | Collapse and overflow are at the top. Drag dismissal starts only in the header. Transport scrolls away. | Pin transport near the bottom, add a lower collapse affordance, and allow downward dismissal at scroll position zero. |
| Swipe player | Back is upper-left. Essential actions are absent. | Put Pause centrally between Previous/Next, with Keep, Ticket and a lower exit control. |
| Atlas and genre | Horizontal language, region and genre choices can disappear above the scroll position. | Add a persistent bottom Filters button opening a searchable sheet with selected values, Clear and Apply. |
| Sleep and speaker | Desk sleep control cycles durations, making a specific choice cumbersome. | Reuse Settings' explicit duration picker in a bottom sheet. Show remaining time and Cancel. |
| Passport and station details | Opening a saved station adds an intermediate step. Sheet close is upper-right. | Offer direct Play beside saved entries and keep sheet actions reachable near the bottom. |

Evidence under `android/app/src/main/kotlin/com/elsewheremusic/app/ui/night/` — `NightRoot.kt`, `MiniPlayer.kt`, `DeskScreen.kt`, `SwipePlayerScreen.kt`, `CountryRegister.kt`, `GenrePage.kt`, `SettingsSheet.kt`, `StationSlip.kt`, `PassportScreen.kt`.

Validate with both hands separately on small and tall phones, large text, and gesture navigation.

## 5. Recommended 30-day plan

| Days | Work | Why first |
|---|---|---|
| **1–5** | Repair ticket identity, explicit consent, clock accuracy and confirmed-playback measurement. | Growth depends on a trustworthy destination. |
| **6–10** | Deliver illustrated Android tickets, return tickets, first-listen onboarding and reachable controls. | Establish the sharing experience. |
| **11–15** | Complete swipe playback, preserve queue context and improve stream recovery. | Retain listeners who arrive through shares. |
| **16–20** | Launch a small, verified **Follow midnight** web experience by December 30, ahead of New Year's Eve. | Capture a time-sensitive international sharing opportunity. |
| **21–25** | Add pinned routines and cross-country sound journeys. | Give people a reason to return after the event. |
| **26–30** | Test real Cast, Auto, Bluetooth, sleep and reconnection scenarios. Review sharing and retention results. | Identify the next investment using observed behaviour. |

### Measure what matters

Extend `usage.ts` and `useDeskRecommendationMetrics.ts` to measure:

- First successful audio and time to first sound.
- Ticket arrivals → confirmed playback → 30 seconds listened → return ticket.
- Successful recovery after stream failure.
- Repeat listening on days one and seven, using privacy-preserving measurement.

No current conversion or retention baseline was verified.

### What not to build

- Public social feeds, followers or compulsory accounts.
- Streaks, leaderboards or competitive stamps.
- Recorded broadcast clips or downloadable radio archives.
- Another major visual redesign before fixing playback and sharing.
- A standalone Wear app, synchronized listening rooms or a public developer platform this month.

**My recommendation:** Make sending a live place as easy and emotionally satisfying as sending a photograph. Then make returning to that place a daily habit. That is Elsewhere's strongest route to organic growth.