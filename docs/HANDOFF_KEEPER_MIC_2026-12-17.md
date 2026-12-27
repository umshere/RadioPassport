# Handoff: keeper mic works once on iPhone, then stops (2026-12-17)

**Status: open. Not fixed.** Live on https://elsewheremusic.com, web only.

## The problem

On the owner's iPhone, hold-to-talk in the keeper sheet works the first time. After a station has started playing, pressing the mic again does not work.

### What the owner reported

1. **First release (`edc4da3`).** With nothing playing, speaking worked: it went to Japan and showed relevant stations. Once the station was playing, pressing the mic paused it and showed "Listening…", and nothing else happened. Pausing, playing and pressing again did not recover it.
2. **After the fix attempt (`de85363`).** "It is not working. First time it is working, I think. Second time it is not working."

### Not yet known

Ask or observe these before changing code:

- What the screen shows on the failing press now: stuck on "Listening…", "I didn't catch that", a permission message, or nothing.
- iPhone model and iOS version.
- Safari tab, or the app added to the Home Screen.
- Whether the second press also fails when no station has ever played. That separates "second use" from "after audio playback".
- Whether the other mic (home search box, `SearchVoice.tsx`) fails the same way after a station has played.
- Whether the phone had loaded the new release (was the page fully reloaded).

## How it is built

| File | Role |
|---|---|
| `app/components/keeper/KeeperMic.tsx` | Mic button. Creates a new `webkitSpeechRecognition` for each press |
| `app/components/keeper/keeperListen.ts` | One turn of listening, with timeouts: 7 s silence, 1.5 s pause, 0.9 s stop grace, 15 s limit |
| `app/components/keeper/KeeperCounter.tsx` (about line 355) | `onStart` pauses the radio; `onEnd` resumes it after 250 ms, then submits the words |
| `app/utils/audioSession.ts` | `navigator.audioSession.type`: `playback` for radio, `play-and-record` for the mic |
| `app/root.tsx` (about line 1390) | The single `<audio>` element; calls `setPlaybackAudioSession()` before playing |

Order on a press: pause radio → set `play-and-record` → `recognition.start()`.
On finish: `abort()` → restore `playback` → resume radio → act on the words.

## What was tried

| Change | Result |
|---|---|
| Switch the audio session to `play-and-record` while listening, then back | Owner says it still fails |
| End the turn ourselves on silence or an unanswered stop, and call `abort()` | Verified only with a fake recogniser; not shown to help on the phone |

All 1064 unit tests pass (1 skipped). They do not cover real Safari behaviour. No test so far used a real microphone or an iPhone.

## Hypotheses (none proven)

1. **The paused live stream still holds the audio session.** `pause()` may not be enough. Try releasing the element while listening (remove `src`, call `load()`), then reattach the stream. HLS stations need hls.js detached and reattached too.
2. **Changing `audioSession.type` does not help, or hurts.** Test with `openMicSession` and `closeMicSession` turned into no-ops, then with `auto` in place of `playback`.
3. **A second recognition instance fails in Safari.** We call `abort()` and later create a new instance. Try one instance kept and reused, and do not abort after a natural `onend`.
4. **The user gesture is lost or the start happens too early.** `start()` runs right after pausing audio and switching the session. Try starting recognition first, or starting it after the audio element reports `pause`.
5. **Web Speech in Safari is not reliable enough after media playback.** Fallback: record with `getUserMedia` and `MediaRecorder`, then transcribe on the server. This costs money or quota, and the privacy text in `app/routes/legal.tsx` would need updating. Ask the owner first.

## Suggested first step

Get evidence from the phone before another fix. Log `start`, `audiostart`, `soundstart`, `speechstart`, `result`, `error` (with `event.error`), `end`, plus `audioSession.type` and the audio element's `paused` state.

View the log with Safari Web Inspector (iPhone cable to the Mac; enable Web Inspector under iPhone Settings → Safari → Advanced), or show it on screen behind a `?micdebug=1` flag.

Then run: press before any playback, press again, play a station, press twice.

## Done means

On a real iPhone: play a station, say "play some jazz", then speak twice more. All three are heard, and the radio returns each time. "Stop" leaves it stopped.

## Working notes

- The code is on `main`. The checkout at `~/Code/RadioPassport` is on `android/redesign` and **does not have these files**. Use `~/Code/RadioPassport-cf` (holds `main`) or a new worktree from `origin/main`.
- Node 22: `export PATH=$HOME/.nvm/versions/node/v22.23.2/bin:$PATH`
- Checks: `npx tsc --noEmit` and `npx vitest run`
- Deploy: `npm run ship` from `main` only (Cloudflare Workers). One ship at a time.
- Commits: `3e24615` (station finding, works by typing), `edc4da3` (mic and voice commands), `de85363` (fix attempt).
- Typed commands use the same logic as voice, so the problem is in speech input or audio, not in understanding the words.
- Rules: no AI on the audio path, no new paid spending without the owner's yes, never print keys.
