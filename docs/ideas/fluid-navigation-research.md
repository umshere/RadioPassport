# Android fluid navigation research

## Existing navigation

| Surface | State before the change | Back behavior |
| --- | --- | --- |
| Hall, Atlas, Passport | One `ActiveOverlay` value selects a tab. `NightRoot` remembers the most recent tab. | Atlas and Passport fall back to Hall. |
| Atlas Places, Sounds, Artists | Three sibling pages in a local `HorizontalPager`. The pager restores its index but stores no visit history. | Back on Sounds or Artists reached the root handler and closed Atlas. |
| Country | `selectedCountry` inside Atlas, with its own `AnimatedVisibility` and predictive handler. | The local handler normally cleared the country. It could also remain registered while the shared Desk transition or another layer was above it. |
| Artist and genre | The ViewModel replaces `ActiveOverlay` plus the selected ID and latest response for that type. `NightLegacyOverlay` conditionally adds the corresponding full-screen page. | Back removes the whole overlay and reveals the last main tab. Opening another detail replaces the first one, including the previous response for same-type links. |
| Desk, slip, settings, About, Keeper, tour | Desk has a seekable shared transition. Slip and settings are Material dialog windows. About and Keeper use the legacy overlay. | Dialogs own Back while visible. Root handles Desk, then the visible overlay or tour according to its enabled handlers. |

The two causes are independent. Sounds and Artists need a Back destination within Atlas. Artist and genre links need real history with destination identity. Adding another handler to the existing flat overlay would still leave it without a previous detail to reveal. Returning to an artist must also avoid calling the existing open action, which can tune its station.

## AndroidX and motion

- The app pins Activity Compose 1.13.0, Compose BOM 2026.03.01 (animation and foundation 1.10.6) and Navigation 3 1.0.1. The manifest enables the system Back callback. Navigation 3 is already a dependency, and `NavDisplay` supports an explicit stack with separate forward, pop and predictive-pop specs. NightRoot currently owns tab, playback and dialog layering. A localized scene transition keeps those integration points and lets the same motion handle system progress and app touch drags. [Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3) · [NavDisplay API](https://developer.android.com/reference/kotlin/androidx/navigation3/ui/NavDisplay)
- Keep handlers composed with explicit `enabled` gates. The last enabled handler wins, normal flow completion commits, and flow cancellation resets the scene. A Back button or accessibility action can complete without progress events, so it must still pop once. The platform decides its gesture threshold. [PredictiveBackHandler API](https://developer.android.com/reference/kotlin/androidx/activity/compose/PredictiveBackHandler.composable) · [Predictive Back guide](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- Use shared X-axis motion for related screens, with incoming slide and fade and restrained parallax underneath. Keep Elsewhere’s 360 ms `SettleEasing` for directed navigation and use a spring when a drag settles or returns. Reduced motion uses a 140 ms crossfade and respects the platform’s animator scale. [Material shared axis](https://github.com/material-components/material-components-android/blob/master/docs/theming/Motion.md) · [Material 3 motion physics](https://m3.material.io/styles/motion/overview/how-it-works)
- Keep system Back at the physical edge. Start app edge gestures immediately inside the system gesture insets, with no gesture exclusion. Let nested horizontal controls claim their drag first. Main-tab travel wraps at both ends. Atlas body swipes and detail Back have their own scope. [Compose window insets](https://developer.android.com/develop/ui/compose/system/insets)
