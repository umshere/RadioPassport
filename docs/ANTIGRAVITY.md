# Continue Elsewhere in Google Antigravity

Open the existing `RadioPassport` repository root as the project. The product is **Elsewhere**. On the current Mac the checkout is `~/Code/RadioPassport`. For a separate machine, use the GitHub repository with your authorized access and check that the checkout includes this handoff.

Antigravity discovers the root [AGENTS.md](../AGENTS.md) and the existing [Elsewhere deploy](../.agents/skills/elsewhere-deploy/SKILL.md) and [troubleshooting](../.agents/skills/elsewhere-troubleshoot/SKILL.md) skills. Keep the shared files as the project instructions. See Google's [workspace rules](https://antigravity.google/docs/rules/) and [workspace skills](https://antigravity.google/docs/skills) for discovery details.

## First session

1. Open the repo root and check the current branch, commit and working tree with `git status --short --branch` and `git log -1 --oneline`. Keep unrelated local work. If Antigravity opens a separate worktree, confirm these docs are present there before continuing.
2. Read [AGENTS.md](../AGENTS.md), the [docs index](./README.md), [Features](./FEATURES.md), [Changelog](./CHANGELOG.md) and [Roadmap](./ROADMAP.md). Old plans under [docs/archive](./archive/INDEX.md) are historical.
3. Use Node 22 for local work. Install dependencies with `npm install` if needed and launch `npm run dev` at `http://localhost:5173`. See [Environment](./ENVIRONMENT.md) for optional AI settings. Start with the checked-in example and keep existing local credentials intact. Never paste production keys into chat or commit them.
4. Follow the [testing guide](./TESTING_GUIDE.md). Before a release, run `npm test` and `npm run typecheck`. For UI work, exercise the changed interactions at phone, unfolded and desktop sizes.

## Verified baseline on December 4, 2026

The live release was `0cff671` on `main` at [elsewheremusic.com](https://elsewheremusic.com/). It passed 773 tests and typecheck before deployment. Recheck the current head and production state when resuming.

- [Trance](https://elsewheremusic.com/genre/trance) demonstrates the compact dial, Psytrance and the Other skies switcher. Subgenres appear when matching stations passed the directory's last stream check. The displayed station pool can change.
- [Radiohead](https://elsewheremusic.com/artist/radiohead) shows the dedicated stream, the related Rock and Pop links, the related station browser and the Keeper's notebook when available. Production showed 16 related rows during the handoff check. The previous large Dawn, Midday, Dusk and Night boxes have been removed.
- The console mockups informed spacing and layout. Use the current templates and shared player as the implementation baseline. The reference images did not add a second player, an audio waveform analyzer or a new tuning dial.
- Browser checks covered cover, unfolded and desktop widths. Physical hinge behavior, AirPlay and Cast need suitable devices for hardware verification.

## Android & Play Console baseline (December 7, 2026)

- **Branch:** `android/native-app` (`80a29f2`), **JDK 17:** `JAVA_HOME=/Users/umeshmc/.local/jdk-17/Contents/Home`.
- **Android verification:** `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug bundleRelease` (**17/17** unit tests passing; signed R8 `.aab` at `android/app/build/outputs/bundle/release/app-release.aab`).
- **Play Console (`MIRAI SEASONS GROUP LLC`, Developer ID `6371021912164004314`):** App `Elsewhere` (`com.elsewheremusic.app`, App ID `4976210409344652220`), **12/12** setup complete, Internal testing **Active** on release `1 (1.0)` at `https://play.google.com/apps/internaltest/4699525775740189031`.
- **Guides:** [android/RELEASE.md](../android/RELEASE.md) (signing, Play App Signing SHA-256 `B6:52:...`, review timelines, Gradle Play Publisher / `fastlane supply`) and [HANDOFF_ANTIGRAVITY_2026-12-07.md](./HANDOFF_ANTIGRAVITY_2026-12-07.md).

## Release ownership

Use [DEPLOY.md](./DEPLOY.md) and the existing `npm run ship` workflow for production. It pushes `main` as **umshere** and watches the Git-triggered build for that exact commit. Use one release at a time, and verify the canonical site after the build succeeds. If a push happened and only the watch failed, use `npm run ship -- --watch`. A fresh Antigravity session may need its own terminal and browser permissions. Verify account access in that session before relying on it.

## Local CLI Setup & Cross-Agent Delegation (Mac)

Claude Code, Codex, and local orchestrators can call the Google AI Pro CLIs directly as headless workers alongside `grok` and `codex` (full contract in `~/.claude/skills/agent-worker/SKILL.md`, pre-approved in `~/.claude/settings.json`). `GEMINI_API_KEY` is stored in macOS Keychain (`security find-generic-password -a "$USER" -s GEMINI_API_KEY -w` in `~/.zshrc`) — never print, log, or commit the raw key.

| CLI | Path & Auth | Primary Capabilities & Models |
|---|---|---|
| `agy` | `~/.local/bin/agy` (Google AI Pro paid subscription, `umshere@gmail.com`) | Coding, review & native `.mp4` video+audio review (`read_file`) without API-key spend. Default to `gemini-4-hydrogen-high` (routine) and `gemini-4-neon-high` (Opus 5.5-level complex/heavy work); reserve `gemini-4-carbon-*` (costly / Fable-level) for extreme-difficulty tasks only. Run `agy -p "<task>" --add-dir "<repo>" --model gemini-4-neon-high --mode auto --output-format json < /dev/null` (`--mode plan` for read-only; `agy usage`, `agy models`). Docs: https://antigravity.google/docs/cli/reference.md |
| `gemini-api` | `/usr/local/bin/gemini-api` (`GEMINI_API_KEY` via Keychain — currently Free tier) | Stateless media & API tool: `image` (`gemini-nano-banana-2.1`, `-m gemini-3-pro-image`), `video` (`-m gemini-omni-1.2-flash`), `tts` (`gemini-3.8-flash-tts`), `music` (`lyria-3.5`), `analyze` (PDF/audio/video/YouTube), `transcribe` (`gemini-3.5-transcribe`), `generate` (`gemini-4-hydrogen`, `gemini-4-neon`), and `agent run` (`deep-research-max-preview-04-2026`, `antigravity-preview-latest`). Docs: https://aistudio.google.com/docs/cli.md |
| `gemini` | `/usr/local/bin/gemini` (`@google/gemini-cli`, `GEMINI_API_KEY`) | Headless repo worker (`gemini --skip-trust -m gemini-3.8-flash -p "<task>" -o json < /dev/null`). Avoid deprecated `gemini-2.5-*` models on newly issued keys (default set in `~/.gemini/settings.json`). Docs: https://geminicli.com/docs/ |

## Paste into the first Antigravity chat

> Continue Elsewhere from this checkout. Read the root AGENTS.md, then docs/ANTIGRAVITY.md and the linked Features and Changelog. Check the branch and working tree first. Treat the shipped artist and genre layouts as the baseline, preserve the shared playback path, and verify actual UI behavior on phone, unfolded and desktop layouts. Summarize what is shipped and what is still open before taking on new work.
