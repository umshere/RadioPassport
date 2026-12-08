# Elsewhere

Read **AGENTS.md** first, then `docs/README.md` (index) and `docs/FEATURES.md`. Domain / deploy / breaks: `docs/DOMAINS.md`, `docs/DEPLOY.md`, `docs/TROUBLESHOOTING.md`. Skills under `.claude/skills/`.

The native Android app (`com.elsewheremusic.app`) lives on branch `android/native-app`, not here. To release it or check review status use the `elsewhere-android-release` skill.

Deploy is `npm run ship` only. Claude may ship on its own judgment once tests pass (owner-approved 2026-10-11); ships run one after another, never overlapping, and never a second ship of the same commit. Old handoffs are in `docs/archive/` (history, not truth).
