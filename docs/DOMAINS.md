# Domains

Canonical host: **https://elsewheremusic.com**

Heritage host: **https://radiopassport.art** — meant to 308 to the apex. Do not remove it. As of 2026-12-26 it shows a parking page instead, and the registration needs checking at its registrar.

## Live map

| Host | Role |
|---|---|
| `elsewheremusic.com` | Serves the app (Cloudflare Worker Custom Domain) |
| `www.elsewheremusic.com` | Serves the app (Cloudflare Worker Custom Domain) |
| `elsewhere-radio-test.mirai-seasons-group-llc.workers.dev` | Cloudflare Workers preview/staging URL |
| `radiopassport.art` | Should 308 → `elsewheremusic.com` (not working, see above) |
| `www.radiopassport.art` | Should 308 → `elsewheremusic.com` (not working, see above) |

Apex is the share URL. Prefer it over `www` in copy, redirects, and OG.

## Owners

| Thing | Value |
|---|---|
| Registrar + DNS | Cloudflare Registrar & DNS zone `elsewheremusic.com` |
| Zone id | `04116ef99a439b532380e3ba79bdc68f` |
| Cloudflare account | **Mirai Seasons Group LLC** (`85a769bf4c63f8b044252ba1c4278682`) |
| Nameservers | `holly.ns.cloudflare.com`, `yichun.ns.cloudflare.com` |
| Worker | `elsewhere-radio-test` (`wrangler.toml`) |
| WAF Rate Limiting | `Protect Keeper & Trivia APIs` (`495ae9d69fbb4ec99e5bbe4b14e47a32`) — 30 req / 10s per IP on `/api/keeper/*` and `/api/now-playing-trivia` |
| Repo | `umshere/RadioPassport` · branch `main` |

*(Legacy Vercel project `umsheres-projects/radio-passport` / `prj_NcmVEDtctofZCZP7CsU7JieRB0t3` is no longer serving `elsewheremusic.com` after the 2026-12-16 Cloudflare Workers migration. `radiopassport.art` NS stay at its registrar; do not move them unless asked.)*

## Cloudflare DNS (Worker Custom Domains)

Both `elsewheremusic.com` and `www.elsewheremusic.com` are managed automatically by Cloudflare Workers Custom Domains configured in `wrangler.toml`:

```toml
routes = [
  { pattern = "elsewheremusic.com", custom_domain = true },
  { pattern = "www.elsewheremusic.com", custom_domain = true },
]
```

Do **not** manually add external `A` or `CNAME` records on `@` or `www` — Cloudflare returns `[code: 100117]` if externally managed DNS records conflict with Worker Custom Domains.

## Cloudflare CLI (Wrangler)

- Logged-in account: `Mirai Seasons Group LLC` (`85a769bf4c63f8b044252ba1c4278682`).
- Always pass `CLOUDFLARE_ACCOUNT_ID=85a769bf4c63f8b044252ba1c4278682` (or use `npm run ship`).
- Secrets are write-only via `npx wrangler secret put <KEY>` and listed by name via `npx wrangler secret list`.

## Do not

- Do not commit `.env`
- Do not drop `public/FTS.jpeg` (404 wallpaper)
- Do not paywall streams, the Atlas, or Land here
- Do not change nameservers off Cloudflare for `elsewheremusic.com`
