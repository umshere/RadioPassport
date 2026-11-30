# Departures Hall on an unfolded display

On an unfolded phone, Elsewhere should feel like opening a passport. The left page is for tuning and the right page is for browsing. Each page scrolls vertically on its own. One masthead, one player, and one navigation serve the whole spread.

| Left page · Tuning desk | Right page · Departures |
| --- | --- |
| Arrival sky, local clock, split-flap place, Listen live or Resume listening, and the Keeper | Live station board with local clocks, status, and existing save and trip actions |
| Search with Surprise, compact hour rail, and Browse by place | Artist portraits, Sleeves, Your stations, and the existing shelves |
| Tuning controls stay within reach while the page scrolls | Shelves keep their horizontal swipe. The page owns vertical scroll. |

Use a fine center rule and enough inset to keep text and targets clear of the fold. Adapt to a physical hinge gap where the browser exposes one. On a continuous display use the same spread with a narrow gutter. Enable the spread based on usable width per page and available height. Use 700×720 and 768×720 as prototype targets, and keep a single column for the narrow cover screen and short landscape.

## Interactions

- Put Dawn, Midday, Dusk, and Night on one fine line with a small hour-colored marker. Keep the labels visible, preserve the listener's own dotted hour mark, and retain 48px touch targets. Use the existing toggle behavior, including tapping the active hour to clear it.
- Choose Dawn on the left and bring the live Dawn results into view on the right. Use the existing station data and local clocks. The tuning page stays where the listener left it and the current stream plays until the listener picks another station.
- Typing updates the right page without taking focus away from search. Announce the result count politely and provide an explicit way to move focus to results. Keep the existing loading, empty, error, and retry states.
- Keep the Keeper in the arrival scene in spread mode. Keep Atlas, Passport, and Keeper sheets in the existing overlay system. Returning from a sheet or the Desk restores the relevant focus and scroll positions.
- Use one scroll region per page with an accessible name and visible keyboard focus. Respect reduced motion. Keep the dock reachable and make sure both pages can scroll their final control above it.

## Update the Claude design system first

Open the [Claude design system artifact](https://claude.ai/artifact/KKCEZDJp8YyEuvQhSjaJEg) and use the repository's [design spec](DESIGN_SPECS.md) and CSS as the reference. Add **Book Spread** and **Compact Hour Rail** patterns. Show the folded cover and unfolded layout, Day and Night, idle browsing, Dawn selected, and active search. Annotate the shared dock, scroll boundaries, fold clearance, and focus behavior. Use existing Newsreader, Schibsted Grotesk, Azeret Mono, square controls, and semantic ink, bone, foil, lacquer and hour tokens. Add shared layout tokens for page inset and gutter if the prototype needs them.

## Implement from the approved design

1. Use the landing/main boundary in [HomeRedesign](../app/pages/HomeRedesign.tsx) to create the two scroll owners. Use the same state and mounted controls across layouts. Follow the WebKit flex-scroller guidance in [AGENTS.md](../AGENTS.md).
2. Reuse [HomeGates](../app/components/home/HomeGates.tsx) and [HourRail](../app/components/radio-passport/HourRail.tsx). In [14-home.css](../app/styles/14-home.css), the current Hall overrides hide the cursor and box each stop. Replace those overrides with the compact treatment. Preserve the shorter Sky and Sleeves from the current Hall.
3. Make the Hall's `scrollToBoard`, [Hall return state](../app/utils/hallReturn.ts), and [Keeper guide](../app/hooks/home/useHomeGuide.ts) aware of scroll ownership. Preserve a visible station or section anchor across a fold/unfold when possible, and retain separate scroll offsets for returning to the spread. Keep the shared player and audio element mounted.
4. Record the final patterns and breakpoints in [DESIGN_SPECS.md](DESIGN_SPECS.md) and [RESPONSIVE_DISPLAY_PLAN.md](RESPONSIVE_DISPLAY_PLAN.md) when implementing.

## Acceptance checks

- Exercise 320×720 and 390×844 cover layouts, 700×720 and 768×720 spread candidates, 844×390 and 1024×600 short layouts, and 1280×800 desktop.
- With audio playing, search active, and a sheet open, resize from cover to spread and back. Confirm the same audio element and stream, query and sheet state, and that the listener can return to the same content. Separately verify Desk return and both page offsets.
- Scroll each page independently. Select and clear Dawn while playing. Type a query, use the keyboard to reach results, and verify a final row clears the dock. Check long place names, Day and Night contrast, and reduced motion.
- Run the repository tests, typecheck, and lint during implementation. Check physical iPhone Safari and the installed web app for focus, keyboard dismissal, safe areas, and rotation.

## Prompt for Claude

> Read AGENTS.md and this spec. Update the Elsewhere design system artifact first with Book Spread and Compact Hour Rail. Use the current RadioPassport Hall, including the shorter Sky and Sleeves, as the baseline. Then implement the approved design in this PR branch. Keep the cover layout usable, give each unfolded page its own vertical scroller, and preserve playback, search focus, and return state through resizing and navigation. Verify the acceptance checks and update the repo design docs to match the implementation.
