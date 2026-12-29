# Cloudflare Workers Production Deployment

Production deployment of Elsewhere (Radio Passport) on Cloudflare Workers under the **Mirai Seasons Group LLC** account (`85a769bf4c63f8b044252ba1c4278682`, Free plan).

`elsewheremusic.com` (Registrar + DNS zone `04116ef99a439b532380e3ba79bdc68f`) was moved into Mirai Seasons Group LLC and bound to the Worker via Custom Domains on 2026-12-16.

## Live URLs

- `https://elsewheremusic.com` (custom domain)
- `https://www.elsewheremusic.com` (custom domain)
- `https://elsewhere-radio-test.mirai-seasons-group-llc.workers.dev`

## What Changed

All changes live on branch `cloudflare/port` (cut from `origin/main` at `fe45345`). The default Vercel build (`npm run build`, `@vercel/remix`) is unchanged.

| File | Purpose |
|---|---|
| `wrangler.toml` | Worker config (`elsewhere-radio-test`), `account_id = "85a769bf4c63f8b044252ba1c4278682"`, `nodejs_compat`, `compatibility_date = "2025-04-01"`, `[assets]` pointing to `./build/client` |
| `worker.ts` | Cloudflare Worker `fetch` handler wrapping `@remix-run/cloudflare` `createRequestHandler(build)` and adding CORS headers on `/api/*` |
| `app/entry.server.cloudflare.tsx` | Web-streams SSR entry using `renderToReadableStream` from `react-dom/server` (no `node:stream`) |
| `server/cloudflare/resvg-shim.ts` | Stub for `@resvg/resvg-js` (native `.node` addon unavailable in Workers) |
| `server/cloudflare/harfbuzz-shim.ts` | Stub for `harfbuzzjs` (top-level `FinalizationRegistry` rejected by Workers script validation) |
| `vite.config.ts` | Conditional `CLOUDFLARE_BUILD=1` mode: omits `vercelPreset()`, swaps `entry.server`, aliases `@remix-run/node` → `@remix-run/cloudflare` and `@resvg/resvg-js` / `harfbuzzjs` shims, sets `ssr.target = "webworker"`, externalizes `node:*` builtins |
| `package.json` | Added `build:cf` script (`CLOUDFLARE_BUILD=1 remix vite:build`), `@remix-run/cloudflare@2.16.7`, and devDependencies `wrangler`, `@cloudflare/workers-types` |
| `tsconfig.json` | Excluded `worker.ts` and `app/entry.server.cloudflare.tsx` so `@cloudflare/workers-types` does not alter global `Response.json()` typing in the Node/browser codebase |

### The home is a saved file (Free plan CPU limit)

Workers Free allows 10 ms of CPU per request; rendering the home takes 300-650 ms, so visitors got error 1102 (measured 2026-12-29: 13 of 37 loads). `npm run build:cf` now ends with `scripts/snapshot-home.mjs`, which renders the home into `build/client/_snapshots` (24 UTC hours x 3 deals, plus the `/_root.data` and Android `/?_data=` answers). `server/cloudflare/homeSnapshot.ts` serves them before any other work, with `X-Elsewhere-Snapshot: 1`.

- The station list is as fresh as the last ship. To refresh it: `npm run ship -- --skip-push`.
- `/?tune=`, `?room=`, `?atlas=` and any other parameter still render live, as do all other pages.
- The build fails rather than save a home with fewer than 100 stations (directory outage).

### Node-Only APIs Found in Server Code

- `app/entry.server.tsx`: `node:stream` (`PassThrough`), `renderToPipeableStream`, `@remix-run/node` (`createReadableStreamFromReadable`) — bypassed in `CLOUDFLARE_BUILD=1` via `app/entry.server.cloudflare.tsx`.
- `app/services/artist/artistPage.server.ts`: `node:crypto` (`createHash`) — supported via `nodejs_compat`.
- `server/http/publicUrl.ts`: `node:net` (`isIP`) — supported via `nodejs_compat`.
- `app/routes/admin.tsx`: `node:child_process` (`execSync`), `node:crypto` (`createHash`, `timingSafeEqual`), `process.cwd()` — `execSync` is wrapped in `try/catch` and only used for local dev git info.
- `app/services/admin/counters.server.ts`: `node:fs`, `node:path`, `process.cwd()` — wrapped in `try/catch`; falls back cleanly to no-op when filesystem is unavailable.
- `app/services/cast/castArt.server.tsx` & `app/services/ticket/renderTicket.server.tsx`: `@resvg/resvg-js` + `harfbuzzjs` — shimmed in `CLOUDFLARE_BUILD=1`; routes catch the error and return their designed 302 fallbacks (`/elsewhere-og.jpg` and `/icons/artwork-512.png`).
- `app/services/cast/castArtSource.server.ts` & `app/services/ticket/ticketAssets.server.ts`: `Buffer.from(...)` — supported via `nodejs_compat`.
- `process.env.*`: populated automatically by Workers `nodejs_compat` from Worker vars and secrets.

## What Works (Verified 2026-12-15)

- `/.well-known/assetlinks.json` — `200`, byte-for-byte match (`437` bytes) with `https://elsewheremusic.com/.well-known/assetlinks.json`.
- `/api/radio-catalog?stations=250` — `200`, identical JSON keys and station count (`250`) as production.
- `/api/station?uuid=595687e1-9fa0-49d7-8cb7-d6ed63f6d8b3` — `200`, identical JSON shape and station record as production.
- `/api/now-playing?url=https%3A%2F%2Fxmas-node1.zip.wf%2Flive.aac` — `200`, identical JSON keys (`status`, `track`) as production.
- `/?_data=routes%2F_index` — `200`, identical JSON keys and station count (`196`) as production.
- `/artist/bob-dylan?_data=routes%2Fartist.%24id` — `200`, identical JSON keys as production.
- `/genre/jazz?_data=routes%2Fgenre.%24slug` — `200`, identical JSON keys and station count (`50`) as production.
- `/icons/artwork-512.png` — `200 image/png`.
- `/api/now-playing-trivia?title=Merry%20Christmas&artist=Bleachers&source=ai` — `200`, returns AI-generated trivia using migrated `GEMINI_API_KEY` / `AI_PROVIDER` / `GEMINI_MODEL`.
- Mobile browser check (`390x844`): Departures Hall renders cleanly, pressing **Listen live** connects directly to the broadcaster stream (`https://xmas-node1.zip.wf/live.aac`), updates ICY now-playing text, and advances the player dock stamp.

## What Is Missing / Deferred

1. **`FIRECRAWL_API_KEY`** is not set on the Worker. Every other production secret and feature flag is (checked with `wrangler secret list`, 2026-12-26), including the Keeper flags, `TYPESAFE_API_KEY` and `ADMIN_KEY`.
2. **Dynamic ticket & cast-art PNG rendering**: `@resvg/resvg-js` and `harfbuzzjs` are shimmed out on Workers, so `/ticket/<uuid>.png` and `/cast-art/<uuid>.png` return 302 redirects to `/elsewhere-og.jpg` and `/icons/artwork-512.png` instead of rendered PNGs. If dynamic PNGs are needed on Workers later, either switch to `@resvg/resvg-wasm` (watch the 3 MiB Free plan / 10 MiB Paid plan compressed bundle limit) or offload rendering.
3. **Caching**: static assets are cached by Cloudflare Assets; API routes rely on upstream `Cache-Control` headers. (The `/admin` counters work: the Upstash/KV credentials are set.)
4. **Rate limits**: the WAF rule in [DOMAINS.md](./DOMAINS.md) covers `elsewheremusic.com`; nothing is configured on `workers.dev`.

## Cutover (done 2026-12-16)

`elsewheremusic.com` and `www` serve from the Worker, and the zone is in Mirai Seasons Group LLC. Current domain facts are in [DOMAINS.md](./DOMAINS.md), the deploy runbook is [DEPLOY.md](./DEPLOY.md), and analytics are in [ENVIRONMENT.md](./ENVIRONMENT.md#visitor-analytics).
