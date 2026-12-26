# Environment variables

Everything the code reads from `process.env` (updated 2026-12-16). All are server-side except the keeper flag, which reaches the client through the root loader. Put them in `.env` locally (never commit it) and in Cloudflare Workers (`wrangler secret put`) for production. Template: `.env.example`.

Not to be confused with [ENVIRONMENT_LIGHT.md](./ENVIRONMENT_LIGHT.md), the foliage light.

## AI provider

| Variable | Description |
|---|---|
| `AI_PROVIDER` | `heuristics`, `openai`, `gemini`, `openrouter` or `ollama`. Names the preferred provider. Unknown values fall back to `openai`. Order tried: the preferred one (unless `gemini`), then heuristics, openrouter, openai, ollama, gemini last. Only providers with credentials take part |
| `USE_MOCK` | `true` makes `/api/ai/recommend` return the bundled mock mix |
| `HEURISTICS_BASE_URL` | LiteLLM gateway origin. Default `http://localhost:4000` |
| `HEURISTICS_API_KEY` | Gateway key. Turns the heuristics provider on |
| `HEURISTICS_MODEL`, `HEURISTICS_FALLBACK_MODEL` | In `.env.example` but **not read**. The gateway model is hard-coded to `deepseek-v4-flash` in `app/services/ai/gateway.ts` (cost lock) |
| `GEMINI_API_KEY` | Turns Gemini on. Used by the provider chain, trivia and the Keeper |
| `GEMINI_MODEL` | Default `gemini-3.5-flash-lite` |
| `GEMINI_DECISION_MODEL` | Model for the Gemini Decisions API (`POST /v1beta/decisions`). Default `gemini-decision-2`. Used for ICY song-change classification, home knowledge search queries, and Jev fallback |
| `KEEPER_SECOND_OPINION` | Trial, default off (`true` in production). When Jev is under 0.5 confident about a Keeper question, also ask Gemini Decisions API |
| `GEMINI_API_VERSION` | Default `v1beta`, falls back to `v1`. `v1` does not support JSON output |
| `OPENROUTER_API_KEY` | Turns OpenRouter on. Also the Keeper's last fallback |
| `OPENROUTER_MODEL` | Default `openrouter/free` |
| `OPENROUTER_MODELS` | Comma-separated fallbacks after `OPENROUTER_MODEL`. `openrouter/free` is appended last |
| `OPENROUTER_TRIVIA_MODEL`, `OPENROUTER_TRIVIA_MODELS` | Same, for now-playing trivia. Falls back to the general ones |
| `OPENAI_API_KEY`, `OPENAI_MODEL` | OpenAI. Model default `gpt-4o-mini` |
| `OLLAMA_URL`, `OLLAMA_MODEL` | Local Ollama. Model default `radio-passport` |

## The Keeper

| Variable | Description |
|---|---|
| `KEEPER_ASK_ENABLED` | `1`, `true`, `on` or `yes` turns on `/api/keeper/route`, `/api/keeper/ask`, `/api/keeper/fact`, `/api/keeper/home`, and the desk's question box and murmur facts. Default off (routes return 404 `keeper_off`; the sheet answers from local facts only). Public, not a secret. Read once per visit in the root loader |
| `KEEPER_JOURNEY_ENABLED` / `KEEPER_JOURNEY_UI_ENABLED` | Enables the Keeper Journey server routes and UI (`true` in production) |
| `TYPESAFE_API_KEY` | TypeSafe System One (Jev) key for routing questions to an intent. Server only, never sent to the client or logged. Empty means the keyword rules route instead |
| `ADMIN_KEY` | Secret that opens `/admin` on the live site (`/admin?key=...` once per browser). Unset means `/admin` is 404 on the live site. Server only |
| `KV_REST_API_URL` / `KV_REST_API_TOKEN` | Optional. Upstash Redis or Vercel KV REST endpoint for the anonymous visitor counters (`UPSTASH_REDIS_REST_URL` / `_TOKEN` also work). Without it, production only logs; a dev machine falls back to `.data/counters.json`. Set the same values in the local `.env` to read live numbers in `/admin` |

## Track facts

| Variable | Description |
|---|---|
| `FIRECRAWL_TRIVIA` | `1`, `true`, `yes` or `on` enables web evidence for AI trivia. Default off |
| `FIRECRAWL_API_KEY` | Firecrawl key. Evidence is fetched only when this is set and `FIRECRAWL_TRIVIA` is on |
| `MUSICBRAINZ_MIN_INTERVAL_MS` | Minimum spacing between outbound MusicBrainz calls per process. Default `1000`. Use `0` in tests |

## Other

| Variable | Description |
|---|---|
| `NODE_ENV` | Standard |
| `NPM_CACHE` | Not app config. Used by `scripts/ship.mjs` and by the deploy runbook to point npm and Wrangler at a writable cache |
| `ENABLE_RAPTOR_MINI` | In `.env.example` but **not read** by any code. `uiStore.raptorMiniEnabled` is a hard-coded flag |

## Production

Cloudflare Workers (`elsewhere-radio-test` in Mirai Seasons Group LLC `85a769bf4c63f8b044252ba1c4278682`, serving `elsewheremusic.com` and `www.elsewheremusic.com`): `AI_PROVIDER`, `GEMINI_MODEL`, `GEMINI_API_KEY`, `OPENROUTER_API_KEY`, `OPENROUTER_MODEL`, `KEEPER_ASK_ENABLED=true`, `KEEPER_JOURNEY_ENABLED=true`, `KEEPER_JOURNEY_UI_ENABLED=true`, `KEEPER_SECOND_OPINION=true`, `TYPESAFE_API_KEY`, `ADMIN_KEY`, `KV_REST_API_URL`, `KV_REST_API_TOKEN`, `KV_REST_API_READ_ONLY_TOKEN`, `KV_URL`, `REDIS_URL`, `FIRECRAWL_TRIVIA`, `USE_MOCK`, `VITE_GEMINI_MODEL` (all set via `wrangler secret put`; never paste keys into chat or commit them). There is no Heuristics gateway in production. Secret updates take effect immediately on Cloudflare Workers (or redeploy with `npm run ship -- --skip-push`). See [DEPLOY.md](./DEPLOY.md) and [CLOUDFLARE_PORT.md](./CLOUDFLARE_PORT.md).

Audio recognition (to name a song when a station sends no title) is not built. It would need a recognition service key added via `wrangler secret put` by the owner. See [ROADMAP.md](./ROADMAP.md).

## Visitor analytics

Cloudflare Web Analytics covers visitors and page views. Cloudflare injects its script (`static.cloudflareinsights.com/beacon.min.js`) at the edge on `elsewheremusic.com` and `www`, so there is nothing in the app code and it does not appear on localhost. Read it in the Cloudflare dashboard: Mirai Seasons Group LLC → Web Analytics → `elsewheremusic.com`. Vercel Web Analytics was removed on 2026-12-17 after the move to Workers (its script only exists on Vercel hosts), so its dashboard reads zero from 2026-12-18. The app's own anonymous counters (`/admin`, see FEATURES.md 10.1) cover the product events page analytics cannot see: tickets sent, joins from a share, Keeper opens and questions.
