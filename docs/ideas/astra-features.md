# Android feature review

Saved 2026-12-08 as written by Astra (gpt-6.2-astra via Codex), local file paths trimmed. Claims are not all verified.

1. **Give shared tickets a “Listen live” button — medium.** Android immediately tunes the station when a ticket link opens. An artist link can also start playback. Show the station and place first, and let the recipient tap to listen. Someone already listening should be able to look at a friend’s ticket without losing their station. Then add **ticket image sharing — small**. Android already sends the link, and the web already renders the ticket image. Send both so the picture still leads somewhere. [Link handling](android/app/src/main/kotlin/com/elsewheremusic/app/ui/ElsewhereViewModel.kt:422) · [Current sharing](android/app/src/main/kotlin/com/elsewheremusic/app/MainActivity.kt)

2. **Show the actual local time — medium.** The app says “It’s 09:14 in [city],” but calculates that minute from longitude. A city’s clocks follow its time zone and daylight-saving rules. Use local civil time wherever a zone is known. Elsewhere, show an approximate part of day. This matters more to the promise of “someone else’s now” than adding another playback control. [Clock calculation](android/app/src/main/kotlin/com/elsewheremusic/app/data/ElsewhereModels.kt:97)

3. **Put kept stations within one tap of home — small.** Recently played already has a home row. Kept stations sit below the stamp history in the Passport, so every new stamp pushes favorites farther away. Give that home row **Kept / Recent** choices and let the Passport focus on places heard. [Home and Passport](android/app/src/main/kotlin/com/elsewheremusic/app/ui/screens/ElsewhereApp.kt:2710)

4. **Build Android Auto — large.** It earns its own listening surface. Start with Kept, Recent, and Resume. Fold **voice play** into that work for named stations. Drop a separate in-app voice interface. **Data saver — medium** comes next. Offer lower-bitrate choices on mobile data and show the reported bitrate before tuning.

5. **Remove the launch-time notification prompt — small.** Android asks before the listener has heard a station. Defer the request until a feature needs it. [Launch flow](android/app/src/main/kotlin/com/elsewheremusic/app/MainActivity.kt:39)

6. **Drop the wake-up alarm (large), Quick Settings tile (small), and stamp haptic (small).** An unreliable stream makes a poor alarm. Shortcuts already cover quick entry, and a stamp already gets visible acknowledgment. **Defer the home-screen widget (medium)** until it can offer something distinctive, such as a kept station’s city and current hour at a glance.
