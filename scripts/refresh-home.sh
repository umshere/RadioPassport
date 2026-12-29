#!/bin/bash
# refresh-home.sh — re-ship the code that is already live so the saved home gets
# today's stations. Run daily by launchd (com.elsewhere.refresh-home); see docs/DEPLOY.md.
#
# It must never put new code live or get in the way of work, so it skips unless
# main is clean, equal to origin/main, and is the commit that is live.
#
#   scripts/refresh-home.sh --dry-run   every check, no deploy
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1
export PATH="$(dirname "${NODE_BIN:-$(command -v node)}"):/opt/homebrew/bin:/usr/local/bin:/usr/bin:/bin"
export GIT_TERMINAL_PROMPT=0
SITE="https://elsewheremusic.com"

say() { echo "$(date '+%Y-%m-%d %H:%M:%S') $*"; }
skip() { say "SKIPPED: $*"; exit 0; }
fail() {
  say "FAILED: $*"
  osascript -e 'display notification "The home page kept its older stations. See ~/Library/Logs/elsewhere-refresh-home.log" with title "Elsewhere daily refresh failed"' >/dev/null 2>&1
  exit 1
}

# launchd may start this as the Mac wakes, before the network is back.
for _ in 1 2 3 4 5 6; do
  curl -sf --max-time 10 -o /dev/null "$SITE/.well-known/assetlinks.json" && online=1 && break
  sleep 10
done
[ -n "${online:-}" ] || fail "the site or the network is unreachable"

[ "$(git rev-parse --abbrev-ref HEAD)" = main ] || skip "not on main"
[ -z "$(git status --porcelain)" ] || skip "uncommitted changes"
remote="$(git ls-remote origin refs/heads/main | cut -f1)"
[ -n "$remote" ] || fail "could not read origin/main"
[ "$remote" = "$(git rev-parse HEAD)" ] || skip "main and origin/main differ"
pgrep -f 'scripts/ship\.mjs|wrangler.* deploy' >/dev/null && skip "another ship is running"

live="$(curl -sf --max-time 20 "$SITE/_snapshots/commit.txt")" || fail "could not read which commit is live"
[ "$live" = "$(git rev-parse HEAD)" ] || skip "main has code that is not live yet (live: ${live:0:7})"

[ "${1:-}" = "--dry-run" ] && { say "OK: would refresh $(git rev-parse --short HEAD)"; exit 0; }

npm run ship -- --skip-push 2>&1 | tail -3
[ "${PIPESTATUS[0]}" = 0 ] || fail "ship failed (Cloudflare login expired?)"
sleep 5
curl -s --max-time 20 -D - -o /dev/null "$SITE/" | grep -qi '^x-elsewhere-snapshot: 1' || fail "the live home did not answer after the ship"
say "OK: refreshed the home at $(git rev-parse --short HEAD)"
