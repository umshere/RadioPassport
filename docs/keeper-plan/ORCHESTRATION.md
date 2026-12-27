# Claude-led parallel implementation

Use [work.csv](work.csv) as the dependency list. The pilot ends at REVIEW. The later rows describe future releases and are not automatically queued. A wave gives the earliest planned start. Dependencies must have accepted evidence and must be integrated into the appropriate local base before a successor starts.

## Establish two baselines

On December 12 the local web ref was `main` at `00da104`, checked out at `/Users/umeshmc/Code/_ship-main` with unrelated token and aurora CSS edits. Android was `android/redesign` at `b321ebe` in `/Users/umeshmc/Code/RadioPassport`, ahead of the remote tracking ref by 40 commits. The trees differed across 98 web files. These are observations, not permanent pins. The main branch’s Android pointer was older. Verify the active redesign base using its PlayQueue and service changes. Do not replace it with the older tracking branch.

1. Read AGENTS.md and applicable instructions on each branch. Inspect `git worktree list`, `git status --short --branch` on both checkouts, `git rev-parse main android/redesign` and recent commits. Check remote freshness where available. Record deviations. Never stash, reset, prune or copy a working directory over another.
2. Freeze one web commit and one Android commit, including the latest accepted work for each. Branch from clean committed trees. The web backend lives with web main. Never merge the Android branch wholesale into web or pull an absent implementation file from a different branch. If a named path has moved, locate the owner on that base and update the brief before edits.
3. The packet may be uncommitted or only on Android. From the original folder, record `shasum -a 256 CONTRACT.md cases.json features/*.feature`. Supply each worker its own read-only copy outside tracked product paths or paste its relevant contents into the brief. Confirm it can read them. Do not assume cross-worktree visibility. Include the visual reference for UI owners.
4. Claude maintains separate local integration branches and isolated worker worktrees, one task per directory. Use Git-created worktrees under `/Users/umeshmc/.codex/worktrees/<unique-name>/RadioPassport`, default `codex/keeper-<task>-<run>` branch names. If created in Codex Desktop attach them to that chat using the available attachment tool. Use the integration tip as the base. Record starting SHA, task, owner, allowed paths, PID, log, status and test evidence in a run ledger outside Git. Never point workers at the two shared checkouts.

## Run in waves

| Wave | Claude | Grok CLI | Codex CLI |
|---|---|---|---|
| 0 | Freeze references, consent scope, fixtures, tests and ownership | — | — |
| 1 | Design and exact copy | Offline label pipeline with synthetic fixtures | Pure interpretation and matching |
| 2 | Server API, fallback and budget guards | Android presentation against fixtures | Web presentation against fixtures |
| 3 | Measurement ingestion and reporting | Android service, failure and queue restoration | Web player, failure and queue restoration |
| 4 | Integrate branches and prepare real QA | Web measurement | Android measurement |
| 5 | Verify complete products and evidence | Review Codex implementation read-only | Review Grok implementation read-only |

For Claude-written API and analytics changes, assign a separate fresh reviewer from a different family. Never present review of a worker’s own changes as independent. Review the complete integrated diff after each wave and repeat after fixes. Limit concurrency to distinct write scopes. Serialize a second writer, device tests on a shared serial, fixture changes, dependency lockfiles and the same test server port. The lead may continue independent tasks if a sibling blocks. Avoid nested dispatch.

**Model selection.** Pick the strongest available reasoning configuration for the contract, queue races, privacy, failures and final review. Standard coding defaults suit isolated UI, fixtures and data jobs. Use faster options for mechanical read-only checks only when available. Check actual installed versions, default model, authentication and quota before dispatch, record what was used when visible, and leave CLI model selection on automatic unless Ums explicitly names a model. Route a task to a capable available tool instead of silently substituting a lower-quality verdict. No new API billing or premium overages are assumed. When quota runs out, preserve partial diffs, mark the task partial and reassign the same brief with a new independent reviewer.

## Ownership by branch

- **DATA** owns `scripts/label-stations.mjs`, new dry-run fixtures and dedicated tests. Do not replace the shipped JSON or call the paid service in the pilot. **MATCH** owns new pure modules under `app/services/keeper/journey/`. **API** owns the new route, guard, invocation from existing Keeper code, integration tests, server label adapter and rate controls. Coordinate any changes to keeperTopic.ts, keeperIntent.ts, jev.server.ts and keeper.server.ts through API only.
- **WEB** owns ListenRedesign.tsx, DeskOnAir.tsx, KeeperCounter.tsx, useKeeperTalk.ts, client adapters, keeperVoice.ts and existing owning CSS. **WEBPLAY** takes over after WEB acceptance and may touch playerStore.ts and existing transport hooks where required. Keep Room ownership with the dock. **COUNT** owns app/utils/usage.ts, api.usage.ts and server counters. **WEBMETRIC** then owns useDeskRecommendationMetrics.ts or its sibling and UI call sites. Preserve existing web main’s search, settings, aurora and routing.
- **ANDROID** owns Night UI, KeeperNotes.kt, DeskScreen.kt, NightActions.kt, ElsewhereApi.kt, DTOs and ViewModel. **DROIDPLAY** takes over after ANDROID acceptance and may touch LibraryStore.kt, PlayQueue.kt, ElsewherePlaybackService.kt and RadioPlayerController.kt. **DROIDMETRIC** follows both integrations. Consult android/DESIGN.md, use the repo UI reviewer for Compose changes and before release, compare screenshots. Do not change application ID, signing or Play configuration.
- Every implementer owns corresponding uniquely named tests. Claude alone coordinates dependency changes, contract revisions and final docs. A change outside a task’s allowed files needs a revised allocation from Claude first.

## Worker brief template

```text
TASK <ID> / <run> / <base SHA> / <absolute worktree>
ROLE <implementer or independent reviewer>. Other workers are active. Do not revert their work.
GOAL <one observable result from work.csv>. Read <packet path>, contract digest <digest>.
SCOPE <explicit branch-relative files and test paths>. Preconditions <accepted IDs>.
ACCEPTANCE <story tags, scenario names and platform>. Include failure and disabled paths.
CHECKS <exact commands>. No production, paid calls, secrets, unrelated cleanup, push or deploy.
Do not commit or create another worker. Report dependency gaps instead of importing another branch.
RETURN STATUS done|partial|blocked, TASK, BASE, FILES including new files, TESTS with outcomes,
EVIDENCE paths, RISKS, BLOCKERS, and final marker <ID>-READY only if all assigned checks passed.
```

### Local CLI examples for Claude

These are dispatch templates for an authorized implementation session. Run in separate shells or background jobs and record PIDs. Set WT to the isolated worker tree, TASK to its complete brief and LOG to a unique private directory outside the repo. Verify CLI paths before each job. Never redirect two runs to the same files.

```sh
/usr/local/bin/grok --version
/usr/local/bin/grok --help
/usr/local/bin/grok models
/usr/local/bin/grok -p "$TASK" --cwd "$WT" --always-approve \
  --output-format json --max-turns 80 < /dev/null > "$LOG/grok.json" 2> "$LOG/grok.err"
```

Use auto-approval only for bounded local implementation in a disposable tree with no secrets. It does not enforce a filesystem sandbox. For read-only review replace auto-approval with `--tools "read_file,grep,list_dir"`. This reviewer cannot run shell tests. Claude reruns those. Parse exit status, JSON type, text and sessionId. No browser or relay for Grok.

```sh
codex --version
codex exec --help
codex exec "$TASK" -C "$WT" -s workspace-write --json \
  -o "$LOG/codex-final.txt" < /dev/null > "$LOG/codex.jsonl" 2> "$LOG/codex.err"
```

For read-only review use `-s read-only`. Check the exit code, JSONL errors and final file. Shell quoting, closed stdin, fresh logs and task-specific paths matter. Treat a blank verdict or quota cutoff as incomplete. Retry one operational error with a narrowed brief after diagnosing it. Do not redispatch over uninspected edits. Follow the installed agent-worker instructions for CLI repair.

## Integrate and prove

1. Claude checks every return against the base, including `git status --short`, `git diff --check`, `git diff --stat`, untracked files and any commits. Confirm only owned files changed. Review actual tests and rerun them. If local commits are authorized, Claude stages only inspected task files and cherry-picks accepted commits into the matching local integration tree. Otherwise transfer reviewed file-specific patches including new files to that tree. Never cherry-pick across product bases. Preserve the worker tree until verified.
2. Run the full web suite on the integrated web base with Node 22, clean local dependencies and test provider stubs. Use `npm test`, `npm run typecheck`, `npm run lint`, `npm run build`. Verify live interaction locally using the four Gherkin viewports, keyboard, reduced motion, browser-supported MP3 and AAC/HLS, and real iPhone WebKit when available. No provider calls from CI. A response code or screenshot alone cannot establish audio.
3. In the Android integration tree, use `cd android` and `JAVA_HOME=/Users/umeshmc/.local/jdk-17/Contents/Home ./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin -Ppreview`. Use a selected emulator or test device for `connectedDebugAndroidTest -Ppreview` and real app flows. Isolate preview data. Verify resize, background, Cast, car and notification queue separately. Mark unavailable devices unverified. Never claim a Play release from a debug build.
4. Run both clients against the same local contract and stub catalog. Verify an older client against the new server and the new clients with the server flag off. Exercise Kochi → Doha → return → Next with station ID, progressing audio, queue and focus evidence. Repeat down-stream, stale-response, profile-clear and analytics cases where applicable. Verify local flags off after a detour.
5. Start with a copy of [evidence.csv](evidence.csv) for this run. Track each expanded case with story ID, platform, test name, base and resulting SHA or patch hash, result, evidence path and reviewer. Separate mocked, browser, device and release evidence. Resolve serious regressions before accepting a wave. After repeated fixes, ask whether the underlying design should change. Report any missing hardware or credentials explicitly.
6. Deliver local changes, test report and rollback plan to Ums. If a later release is requested, follow each branch’s current release playbook. Stage the backward-compatible backend disabled first, then web and Android preview, then controlled activation. Kill switches disable new journeys without interrupting existing audio. No release command belongs to a worker.

## First two dispatches after FREEZE

Use these instructions inside the worker template. Insert the real path, accepted SHA, run ID, contract digest and log directory first. Each worker reports its own diff. Neither worker needs the other’s code.

**DATA · Grok CLI · K01**  
Inspect the current label script and its offline inputs. Add a dry-run plan reporting unique IDs, estimated input, cache hits, invalidations and a configurable batch ceiling. Exercise interrupted runs, malformed rows and conservative token accounting using a mock transport and disposable files. Forbid provider calls in this run, even if credentials happen to be set. Deliver the proposed minimal label-reader shape to Claude. Do not modify the production snapshot, catalog IDs, API code or UI. Show the before and after assertions for K01 and the command Claude can rerun.

**MATCH · Codex CLI · K02 K03**  
Implement pure functions with no I/O for listening intent, constraint validation, shortlist ordering and typed fallback. Use the packet cases and synthetic bad candidates. Accept a mock Jev choice or a timeout as input. Preserve city pop as a complete topic and the real current-title path. Include stable ties, neutral no-match, explicit language selection, location conflicts, recent failures and the mostly-music override. Produce both red and green fixture evidence. Leave actual server routing, provider calls, player and shared UI files to their assigned owners. Claude’s API task must separately prove the live-path regressions against local request handlers.

**DESIGN · Claude**  
Freeze one accessible interaction specification with the two client owners. Agree on the strings, visible stay action, handling of unknown clocks, reduced motion, return placement, disabled states, current-player continuity, and an explicit way to ask without typing. Use existing art. Compare desktop, phone and Android states against the reference. Record any intentional differences once, before the UI jobs start.
