# Keeper plan: correct answers, follow-ups, then more facts

Written 2026-12-12 from the Opus review of the Keeper, checked against `main` 048355d. Phase 1 shipped the same day (`1ade976`). Phase 2 is live on web (`09efed0`) and in Android 1.6.0 on internal testing; phase 3 not started.

## What is wrong today

| Problem | Evidence |
|---|---|
| Follow-ups lose the subject ("tell me more", "where was he born?") | No history is sent: `askKeeper` posts only `question` and `facts`; "born" gets the city's clock (reproduced in the review session) |
| Gemini may answer from memory | `knowledge.server.ts` prompt: "Where you rely on memory, hedge plainly" |
| Wrong article | Wikipedia search takes the first result (`srlimit=1`); "carnatic", "mappila", "Club FM" reach list pages |
| Wrong song | `api.now-playing-trivia.ts` takes `recordings[0]` without checking it matches |
| "Kochi music stations" finds nothing | `stationLabels.json` holds 200 stations, none of the 32 hand-picked ones |

## Phase 1: correct answers (server only)

Reaches web and the current Android app without an app release.

1. No answers from memory. With no matching source, the Keeper says it isn't in the notebook.
2. Right article: skip list pages, require the title to match the topic, use a type hint (music, station, person).
3. Label the 32 hand-picked stations by hand from their name and tags (free; the Jev run would cost money). This fixes the music button.

Done when: "carnatic", "mappila" and "Club FM" give the right article or an honest "not in my notebook"; no answer is produced without a source; "Kochi music stations" returns a station on the live site.

## Phase 2: follow-ups (server, web, Android 1.6.0)

1. The app keeps the last topic for the current station, in memory only, cleared on station change, and sends it with the next question (`about: {topic, kind}`). The server treats it as untrusted text. Old apps that don't send it behave as today.
2. "He", "she", "it", "tell me more", "and the album?" resolve to that topic.
3. New suggested questions: only offer one if the answer isn't already on screen. Name an artist only once a source confirms who they are. Fewer buttons rather than filler.

Done when: a written set of real follow-up chains (English and Malayalam subjects) passes on web and on the emulator, and screenshots at phone size are checked.

## Phase 3: more facts

1. Wikidata for birth date, birthplace and occupation.
2. Stricter song matching, and a retry when MusicBrainz is busy.

Done when: a wrong or unsure match shows nothing instead of a guess.

## Rules

- Gemini only reads a passage we fetched. Free tier only, no new spending.
- Never invent a song title or claim what is on air.
- One ship at a time, `npm run ship`.

## Later

More stations and languages for the return ticket; city artwork on the ticket.
