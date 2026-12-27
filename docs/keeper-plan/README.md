# Elsewhere · The Keeper’s return ticket

**Implementation brief · 12 December 2026 · proposed, unbuilt.** Start with [Claude’s handoff](CLAUDE-HANDOFF.md). The [parallel work plan](ORCHESTRATION.md), [shared contract](CONTRACT.md), [fixtures](cases.json), [cost model](BUDGET.md) and [calculator](calculator.html) travel together. All paths in this folder are relative to this packet. The product is live radio from someone else’s now.

The packet has **19 stories, 26 work assignments, 79 expanded examples and 120 platform checks**. The first release candidate covers 82 checks. All are untested until implementation.

**Pilot question** — Will someone accept a radio recommendation if they understand the connection and know they can get back in one tap?

![Three proposed phone states from Kochi to Doha and back](keeper-story.png)

This strip shows illustrative mobile states. Use the existing web and Android shells. The fixed times, illustrative skylines and player labels in the study are examples. The first engineering milestone requires no new paid art, model, subscription or station batch.

## Stories and acceptance

Each row is a user story. Its ID is also a Gherkin tag. Read all files matching the ID. The [work queue](work.csv) splits a cross-platform story into independently reviewable tasks and identifies predecessors. A shared scenario tagged both web and Android must pass separately on each. Server cases run on the shared web backend. Copy [the evidence template](evidence.csv) to a private run directory for each review. Each row is one expanded example on one platform. All rows start untested. The scenarios are specifications pending test bindings. Implement assertions in the existing test frameworks and cite each scenario or example row in test names or the evidence report. Never count syntax validation as behaviour passing.

### Pilot · K01–K10

| ID | As a listener, I want… | Acceptance and owner |
|---|---|---|
| K01 | reliable station descriptions so I can judge a suggestion without mistaking a format for the current song. | [Offline catalog](features/01-intelligence.feature) · data |
| K02 | “Same city, less talk” and “Keep Malayalam but take me outside India” understood as listening requests so I get a useful action. | [Interpretation](features/01-intelligence.feature) · server |
| K03 | every explicit condition respected so the Keeper asks before broadening my request. | [Matching](features/01-intelligence.feature) · server |
| K04 | ordinary listening and existing questions to work through outages, upgrades and spending limits. | [Compatibility and limits](features/01-intelligence.feature) · server |
| K05 | one timely, optional suggestion so I can try something without interrupting my music. | [Invitation](features/02-return-ticket.feature) · both clients |
| K06 | a named station, a reason and a clear choice to stay so I can decide before switching. | [Ticket](features/02-return-ticket.feature) and [platform controls](features/03-platforms.feature) · both clients |
| K07 | a single action to get back to my original live station and queue so I can take a chance. | [Return](features/02-return-ticket.feature) and [transport](features/03-platforms.feature) · both clients |
| K08 | a meaningful alternative when the signal fails so I can keep listening. | [Failure handling](features/02-return-ticket.feature) and [Cast](features/03-platforms.feature) · both clients |
| K09 | a sense of place and readable controls in day, night and reduced motion so I know where I am. | [Visual states](features/03-platforms.feature) · design and both clients |
| K10 | my listening choices to stay private while the team learns whether the new experience helps. | [Anonymous evidence](features/04-evidence.feature) · server and both clients |

### After pilot evidence

| ID | As a listener, I want… | Acceptance and owner |
|---|---|---|
| K11 | to save a chosen trip separately from optional dated memory and erase either independently. | [Consent](features/05-memory.feature) · both clients |
| K12 | to find last Friday’s station using only real history on this device. | [Recall](features/05-memory.feature) · both clients |
| K13 | a pinned breakfast destination using its own clock so it follows local time. | [Routines](features/05-memory.feature) · both clients |
| K14 | a short, reversible trip that can keep the city and change the language. | [Journeys](features/06-journeys.feature) · server and both clients |
| K15 | a private monthly postcard that only describes places I actually heard. | [Postcards](features/06-journeys.feature) · both clients |
| K16 | to preview exactly what a friend will see and choose which stations leave my device. | [Sharing](features/06-journeys.feature) · server and both clients |
| K17 | trustworthy notebook lines even when a writing provider changes or fails. | [Optional writing](features/06-journeys.feature) · server |
| K18 | to understand Elsewhere with a single real destination and play action on my first visit. | [First minute](features/06-journeys.feature) · both clients |
| K19 | rain or festival requests grounded in timely sources so I can judge the suggestion. | [Live context](features/06-journeys.feature) · research first, disabled by default |

## Visual direction and timing

- **The invitation** belongs beside the station. On web, adapt the existing Desk recommendation area. Android places the invitation near station and transport, above the longer notebook and nearby list. Use a single optional line and one specific action. The manual entry remains accessible from Ask before 60 seconds. Do not stack another promotional panel over the existing suggestion. If the listener stays quiet, keep the radio quiet too.
- **The ticket** opens in place on desktop or in the existing sheet pattern on compact screens. Keep the player reachable and account for keyboard, safe areas and system bars. Show two clocks only when supported, one clear reason, one red switch, and a visible stay action. Reading order follows that order. Plain text for controls, italic Newsreader for place and Keeper, Azeret Mono for telemetry, Schibsted for UI. Use current semantic tokens, square edges, paper only on the ticket and teal only for confirmed signal. Respect 4.5:1 normal text contrast, at least 48 dp Android and aim for 48 CSS px web targets.
- **Arrival** changes the illustration only on real audio start. Propose a single 180–300 ms transition and a small Keeper pose change. No spoken overlay, confetti, forced scroll or modal on landing. Reduced motion cuts immediately. Keep the return action visible and explicitly name the station. The live stream continues in real time. A return never promises a rewind.
- **Art direction** starts with Kochi fishing nets and Doha’s waterfront, then a neutral fallback. Legible silhouettes behind text, one light source, restrained grain, no baked-in text. Test at actual phone size. Reuse the authorized pixel Keeper, backgrounds and licensed fonts. The three-panel drawing is a composition reference. Match the premium quality of the existing genre sleeves before expanding the city set.

## What earns expansion

1. Run the fixture journey on both clients, then real supported streams. Save screenshots for offer, preview, connection, arrival, return, down signal, quiet and reduced motion. Record playback and original Next/Previous before and after. Report unsupported codecs as failures of that path.
2. Suggested formative round with five listeners per client. Ask them to find Malayalam outside India, return to the original station and find a quieter format without coaching. Record completion, mistakes and what they believe the Keeper knows. Aim for four of five per client returning unassisted, with no accidental switches. This is a usability gate, not statistical evidence.
3. Compare the existing experience with the new invitation in the same eligible population. Use the [measurement protocol](CONTRACT.md#measurement) and report counts, time window and uncertainty. Pause expansion for playback regressions, accidental switching, privacy leaks or ambiguous return. Treat small samples as inconclusive.
4. If the pilot is useful, take on K11–K13. Defer paid art expansion, generation, sharing and external feeds until there is a reason to invest. K17’s existing-provider audit can happen earlier as a separate maintenance review.
