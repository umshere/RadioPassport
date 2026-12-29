# Deploy

Ship Elsewhere to production on **Cloudflare Workers**. Domain facts live in [DOMAINS.md](./DOMAINS.md) and Worker architecture details live in [CLOUDFLARE_PORT.md](./CLOUDFLARE_PORT.md).

Trigger: user says **make it live**, **deploy**, **ship**, **push prod**.

The only deploy command is `npm run ship`. The owner has authorised shipping without asking each time (2026-10-11): ship when tests pass and the change is ready. Run ships one at a time and wait for each to finish; never twice for the same commit.

## Identity

| | |
|---|---|
| App | Elsewhere |
| Repo | `umshere/RadioPassport` |
| Branch | `main` |
| Live | https://elsewheremusic.com (and https://www.elsewheremusic.com) |
| Old | https://radiopassport.art → should 308 to the live host (see [DOMAINS.md](./DOMAINS.md)) |
| Hosting | Cloudflare Workers (`elsewhere-radio-test` in Mirai Seasons Group LLC `85a769bf4c63f8b044252ba1c4278682`) |
| GitHub writes | **`umshere` only** |
| npm cache | `${TMPDIR:-/tmp}/elsewhere-npm-cache` |

## Flow

1. Tests. If `vitest` is missing or `npm` hits `EPERM` on `~/.npm`, use a writable cache first:

   ```bash
   export NPM_CACHE="${TMPDIR:-/tmp}/elsewhere-npm-cache"
   npm install --cache "$NPM_CACHE"
   npm test
   npm run typecheck
   ```

2. Commit only what this change needs. Never `.env`. Keep `public/FTS.jpeg` tracked.

3. Push + deploy to Cloudflare Workers from the repo root (on `main`):

   ```bash
   npm run ship
   ```

   That runs `node scripts/ship.mjs`:
   - Pushes `main` to `origin` as **umshere** (using `gh auth token -u umshere`),
   - Builds the Workers bundle (`npm run build:cf`), and
   - Deploys to Cloudflare Workers (`CLOUDFLARE_ACCOUNT_ID=85a769bf4c63f8b044252ba1c4278682 npx wrangler deploy`), serving `elsewheremusic.com` and `www.elsewheremusic.com`.

   Use `npm run ship -- --skip-push` to redeploy the current `main` Worker without pushing to GitHub, or `npm run ship -- --skip-deploy` to push `main` only.

4. Verify:

```bash
curl -sSI --max-time 20 https://elsewheremusic.com/ | rg -i 'HTTP/|location:|server:|cf-ray:'
curl -sS --max-time 20 https://elsewheremusic.com/.well-known/assetlinks.json
curl -sSI --max-time 20 https://elsewheremusic.com/ticket/does-not-exist.png | rg -i 'HTTP/|location:'
```

Expect: apex **200** with `server: cloudflare`, valid `assetlinks.json`, and **302** to `/elsewhere-og.jpg` for ticket PNGs.

## Daily home refresh

The home is a saved file ([CLOUDFLARE_PORT.md](./CLOUDFLARE_PORT.md)), so its stations are as fresh as the last ship. The launchd agent `com.elsewhere.refresh-home` on the owner's Mac runs `scripts/refresh-home.sh` from `~/Code/ElsewhereMusic` every day at 06:15 (or when the Mac next wakes). It re-ships the live commit, the one approved exception to "never twice for the same commit" (owner, 2026-12-29).

- It skips when main is dirty, differs from `origin/main`, has code that is not live, or a ship is running.
- Log: `~/Library/Logs/elsewhere-refresh-home.log`. Check without deploying: `scripts/refresh-home.sh --dry-run`.
- Turn it off: `launchctl bootout gui/$(id -u)/com.elsewhere.refresh-home`, then delete `~/Library/LaunchAgents/com.elsewhere.refresh-home.plist`.

## Do not do this

- Do not `git push` with the active `gh` account if that account is `heuristicsai` — it 403s on this repo.
- Do not `gh auth switch --user umshere` (macOS keyring often fails).
- Do not fall back to SSH (`Permission denied (publickey)` on this machine).
- Do not run bare `npx` against the default `~/.npm` cache if root-owned (`EPERM`).

## Secrets & env changes

Worker secrets (`GEMINI_API_KEY`, `TYPESAFE_API_KEY`, `KEEPER_ASK_ENABLED`, `KEEPER_JOURNEY_*`, `ADMIN_KEY`, etc.; see [ENVIRONMENT.md](./ENVIRONMENT.md)) are managed via Wrangler:

```bash
CLOUDFLARE_ACCOUNT_ID=85a769bf4c63f8b044252ba1c4278682 npx wrangler secret put <KEY>
```

Never commit `.env` or paste secret values in chat.
