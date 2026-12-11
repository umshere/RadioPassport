# Web settings inventory

The site header's **Settings** sheet is the home for listener-wide web choices. Preferences continue to use their existing storage values and keys where one existed.

| Preference or control | Before | Storage / behavior | Home now |
|---|---|---|---|
| Room appearance | `AtmospherePin` in the home sky and About page | `elsewhere-atmosphere` (`night` or `day`); boot-applied before paint | Settings → Theme. The duplicate sky and About controls were removed. There is no Follow phone option on web. |
| Keeper voice | Desk Ask card's chatter button; the Keeper can also answer a contextual “Quiet, please” move | `elsewhere.keeper.hush` (`1`/`0`) | Settings → Quiet Keeper. The desk toggle was removed. A contextual hush request remains available in the Keeper conversation. |
| Motion | Automatic `prefers-reduced-motion` behavior across CSS and interactive effects | Follows the device by default. Settings can also save an explicit reduced-motion choice at `elsewhere-motion-reduced` (`1`/`0`); `1` applies a page-level reduced-motion rule. The device preference is always honored. | Settings → Reduced motion. The choice is applied before paint and reused by motion-sensitive JavaScript. |
| Sleep timer | Player dock's expanded transport | In-memory only; Off, 15, 30 or 60 minutes. Pausing cancels it; reload restores playback paused. | Settings → Sleep timer. The dock's inline timer stays for playback context and uses the same timer state. Choices other than Off require a playing station. |
| Send a friend a ticket | Unlabelled share-arrow button in the site header | Opens the existing ticket sheet; no preference storage | Settings → Send a friend a ticket while a station is playing. Ticket sharing also stays beside the station in the Desk and player context. |
| How it works | Header text link on wide screens and `?` link on narrow screens | `/about` route | Settings → How it works. |
| Show me around | The home Keeper's tour action | Current in-memory home guide; no saved preference | Settings → Show me around, which starts the existing tour when the home is open. |

## Looked at, not listener-wide settings

- `radio-passport-mode` is used by `useListeningMode`. A world mix is temporary and intentionally resolves back to Local on a new visit; the saved `local` value does not represent a meaningful preference. World mixes are started by the home flow, so there is no listening-mode switch in Settings.
- Favourites, stamps, trips, recent stations, queue and shuffle state are listener data or playback state, not settings. Their existing storage is untouched (`radio-passport-journey`, `elsewhere-trips`, and `player-store`).
- Reduced motion previously had no web switch or storage key. The OS setting remains honored; this release adds the explicit web choice described above.
- Other local-storage values are operational records (station availability, guide/keeper presentation, one-per-day visit counting, and the secret trail), not preferences.

No web Theme option follows the phone: the existing room appearance is a manual Night/Day choice. No preference is invented for follow-phone behavior.
