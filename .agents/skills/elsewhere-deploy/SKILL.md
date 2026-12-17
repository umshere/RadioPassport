---
name: elsewhere-deploy
description: >
  Ship Elsewhere (Radio Passport repo) to production on Cloudflare Workers and
  verify elsewheremusic.com. Use when the user says make it live, deploy, ship,
  push prod, wrangler deploy, or /elsewhere-deploy.
---

Read `docs/DEPLOY.md` and execute that runbook. After tests and commit on `main`, ship with `npm run ship` (pushes `main` as `umshere`, runs `npm run build:cf`, and deploys via `wrangler deploy` to Cloudflare Workers in Mirai Seasons Group LLC `85a769bf4c63f8b044252ba1c4278682`). You may ship without asking (owner-approved 2026-10-11) once tests pass; run ships sequentially, never repeat a ship of the same commit, and do not raw `git push` or `vercel --prod` on this machine. Domain facts are only in `docs/DOMAINS.md` and `docs/CLOUDFLARE_PORT.md`. Do not invent a second flow.
