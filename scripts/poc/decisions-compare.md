# Jev vs Gemini Decision 1 (POC, 2026-12-12)

**Keep Jev as the main decider. Trial Gemini Decision 1 only as a second opinion on Keeper questions.**

Run: see the header of `decisions-compare.ts`; numbers in `decisions-compare.results.json`.
Same request bodies and production thresholds for both. One run each, from a laptop.

| | Keyword rules | Jev | Gemini Decision 1 |
|---|---|---|---|
| Keeper question routing (30) | 18 | 26 | 29 |
| Typed search, all fields right (40) | 14 | 38 | 31 |
| Median / p95 time | | 118 / 271 ms | 187 / 725 ms |
| Input tokens, 70 calls | | 42,373 | 23,613 |
| List price per 1M input tokens | | $0.042 | $0.10, or free tier |

- All four Jev routing misses had confidence under 0.5, and Gemini got those four right
  (follow-ups such as "where was he born?" and Manglish such as "ee paattu ethaanu").
  Noticed after the run, on a small set: test again before relying on it.
- Gemini's search misses are mostly extra picks: "Brasil" or "Rock" taken as a language at about 0.5,
  or a country inferred from a language. Thresholds were set for Jev and were not retuned.
- The 30 routing questions were written and labelled for this POC. The 40 search prompts are the
  repo's fixtures, which the Jev path was built against, so they favour Jev.

## Gemini Decisions API (checked in Google's docs)

- `gemini-decision-1`, `POST /v1beta/decisions`, beta, released 2026-11-11.
  `noul`, `choice` (2 to 255 options) and `score` questions, up to 1,000 per request.
- Free tier: 200 requests and 50,000 tokens a minute, 10,000 requests a day.
- **Free-tier content is used to improve Google's products.** Listeners' typed words would be
  included, so decide that (and the privacy text) before using it in production.
- The request shape is nearly the same as Jev's: an adapter is a few lines.

## Trial of the backup (32 new questions)

`second-opinion-eval.ts` runs the real router with `KEEPER_SECOND_OPINION` off and on, at the same 0.5 cut-off.

- Off: 25 right. On: 28 right. Three fixed (all hops to another place), none made worse.
- Gemini's answer was used 5 times in 32.
- The 4 still wrong are ones Jev was fairly sure of (0.58 to 0.76), three in Manglish, so the backup was never asked.
- Phase 2 now answers follow-ups before routing, so "where was he born?" no longer depends on either model.
