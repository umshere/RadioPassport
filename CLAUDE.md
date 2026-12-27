# Elsewhere

Read **AGENTS.md** first, then `docs/README.md` (index) and `docs/FEATURES.md`. Domain / deploy / breaks: `docs/DOMAINS.md`, `docs/DEPLOY.md`, `docs/TROUBLESHOOTING.md`. Skills under `.claude/skills/`.

Native Android (`com.elsewheremusic.app`, Jetpack Compose + Media3) lives in `android/` on `main`, in the same checkout as the web code. Play Store release, signing (`B6:52:...` Play App Signing + `public/.well-known/assetlinks.json`), review timelines, and CLI publishing live in `android/RELEASE.md` and `docs/HANDOFF_ANTIGRAVITY_2026-12-07.md` (Play Console App ID `4976210409344652220`).

To release the Android app use the `elsewhere-android-release` skill.

Deploy is `npm run ship` only. Claude may ship on its own judgment once tests pass (owner-approved 2026-10-11); ships run one after another, never overlapping, and never a second ship of the same commit. Old handoffs are in `docs/archive/` (history, not truth).

For AFK worker dispatch and Google AI Pro capabilities on this Mac (`agy`, `gemini-api`, `gemini`, alongside `grok` and `codex`), use `~/.claude/skills/agent-worker/SKILL.md` (pre-approved in `~/.claude/settings.json`) and see `docs/ANTIGRAVITY.md`:
- `agy -p` (`~/.local/bin/agy`) — Google AI Pro paid subscription coding, review & native video/audio review (`read_file`). Default to `gemini-4-hydrogen-high` (routine) and `gemini-4-neon-high` (Opus 5.5-level heavy work); reserve `gemini-4-carbon-*` (costly / Fable-level) for extreme-difficulty tasks only.
- `gemini-api` (`/usr/local/bin/gemini-api`) — images (`gemini-nano-banana-2.1`, `gemini-3-pro-image`), video (`gemini-omni-1.2-flash`), TTS (`gemini-3.8-flash-tts`), music (`lyria-3.5`), file/YouTube Q&A (`analyze`), transcription (`gemini-3.5-transcribe`), `gemini-4-hydrogen` / `gemini-4-neon` generation, and Deep Research (`GEMINI_API_KEY` is currently Free tier; prefer `agy` for video/file reviews).
- `gemini` (`/usr/local/bin/gemini`) — `@google/gemini-cli` headless repo worker (`GEMINI_API_KEY` loaded from macOS Keychain via `~/.zshrc`; never print or commit raw keys).

## UI changes: look before you say done

For any Android or web UI change, run it and read a screenshot yourself before reporting it done (Android: the emulator, `medium_phone`; web: the built-in browser at phone size). Check: nothing covers a control or text, no unexplained empty space, it holds with a station playing and with nothing playing, and the tap does its job. Prefer layouts that take their own room over floating overlays. Say what you did not check. Key actions must be reachable with one thumb: put them in the lower half, not the top corners.
