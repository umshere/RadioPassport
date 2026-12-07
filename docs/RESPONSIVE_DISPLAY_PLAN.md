# Elsewhere on narrow and unfolded screens

Use the available width and height. A narrow cover screen and an unfolded display are two sizes of the same listening session. Keep the station, audio, search, and open sheets in place through the resize.

1. At narrow widths, keep the Departures Hall and Desk in one column. Keep search sticky while browsing the Hall. Preserve space for touch controls and the dock, including safe areas in landscape.
2. When the Hall has enough width, put the arrival card beside the gates. Use two columns for the Desk at intermediate widths. On short, wide displays, keep the compact Keeper and avoid reserving vertical space for roaming. Allow the installed app to rotate.
3. Verify 320×720 and 390×844 cover layouts, 700×720 and 768×720 opened layouts, 844×390 and 1024×600 short layouts, and 1280×800 desktop. Resize a single tab in both directions. Check that search and sheet state survive, the transport stays accessible, and the last row can scroll above fixed controls. Check a station session with the same audio element before and after resizing.
4. On physical iPhone Safari and in the installed web app, verify keyboard focus and dismissal, safe-area insets, fixed-layer painting, and playback through rotation. Browser emulation covers reflow and app state. Hardware testing covers the actual keyboard, orientation, and compositing behavior.

## Breakpoints as built (2026-11-30)

| Screen | Hall layout |
|---|---|
| Under 700px wide (cover screens, 320×720, 390×844) | One column, one scroller (`.ew-home`), gates sticky under the header, compact hour rail. |
| Under 480px tall (phones on their side, 844×390) | One column, as above, whatever the width. |
| 700 to 1099px wide and 480px tall or more (an unfolded phone, about 960×540 in landscape under Safari's bars; 768×720; tablets), touch screens 1100 to 1399px wide, or two side-by-side display segments | **Book Spread**: `.ew-home` stops scrolling; `.ew-home-landing` (Tuning desk) and `.ew-home-main` (Departures) each scroll. Gutter is 24px, or the hinge gap from `env(viewport-segment-*)`. |
| 1100px and up (1280×800 desktop) | The desktop Hall: arrival card beside the gates in one scroller; the Keeper roams when 700px tall or more. |

The query is `HALL_SPREAD_QUERY` (`app/utils/hallSpread.ts`), mirrored in `14-home.css`; `useHallSpread` keeps the row being read at the top through a fold or unfold, and restores the tuning page's offset when the spread opens again. Physical checks on iPhone Safari, the installed app and a real foldable are still owed (focus, keyboard dismissal, safe areas, rotation, hinge).

The Atlas (countries left, the chosen country's stations right) and the Desk (station page left, postcards and shelf right) open as the same Book Spread at the same sizes.


## Artist and genre pages

These pages use their own layouts. At 700px and wider, the genre title and dial share a row and Other skies sits beside the scrollable station list. The artist page pairs the portrait and dedicated station controls above, then listening and notebook sections beside each other when both are present. On cover screens, Other skies precedes the genre station list and the selectors swipe horizontally. Artist listening and notebook sections stack. The December 4 release was checked in desktop browser emulation at narrow, unfolded and desktop widths. Genre hinge spacing was simulated. Physical hinge behavior is still unverified.
