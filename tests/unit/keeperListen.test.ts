import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { listen, LIMIT_MS, NO_SPEECH_MS, PAUSE_MS, STOP_GRACE_MS, type Recognition } from "~/components/keeper/keeperListen";

/** A recognizer that hears what it is told and never says it has ended. */
const deaf = () =>
  ({ start: vi.fn(), stop: vi.fn(), abort: vi.fn(), onresult: null, onerror: null, onend: null }) as unknown as Recognition;

describe("a turn of listening", () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it("ends by itself when the browser stays silent", () => {
    const onDone = vi.fn();
    listen(deaf(), "en-US", { onWords: vi.fn(), onDone });
    vi.advanceTimersByTime(NO_SPEECH_MS + STOP_GRACE_MS);
    expect(onDone).toHaveBeenCalledTimes(1);
    expect(onDone).toHaveBeenCalledWith("", false);
  });

  it("takes the words after a pause even with no final result or end event", () => {
    const recognition = deaf();
    const onDone = vi.fn();
    listen(recognition, "en-US", { onWords: vi.fn(), onDone });
    recognition.onresult!({ results: [{ 0: { transcript: "play jazz" } }] });
    vi.advanceTimersByTime(PAUSE_MS + STOP_GRACE_MS + LIMIT_MS);
    expect(onDone).toHaveBeenCalledTimes(1);
    expect(onDone).toHaveBeenCalledWith("play jazz", false);
  });

  it("can be started again after a turn that hung", () => {
    const first = vi.fn();
    const second = vi.fn();
    listen(deaf(), "en-US", { onWords: vi.fn(), onDone: first })!.stop();
    vi.advanceTimersByTime(STOP_GRACE_MS);
    listen(deaf(), "en-US", { onWords: vi.fn(), onDone: second })!.cancel();
    expect(first).toHaveBeenCalledOnce();
    expect(second).toHaveBeenCalledOnce();
  });

  it("does not call abort after a natural onend, and calls abort on cancel", () => {
    const rec = deaf();
    const onDone = vi.fn();
    listen(rec, "en-US", { onWords: vi.fn(), onDone });
    rec.onend!();
    expect(onDone).toHaveBeenCalledTimes(1);
    expect(rec.abort).not.toHaveBeenCalled();

    const rec2 = deaf();
    const onDone2 = vi.fn();
    listen(rec2, "en-US", { onWords: vi.fn(), onDone: onDone2 })!.cancel();
    expect(onDone2).toHaveBeenCalledTimes(1);
    expect(rec2.abort).toHaveBeenCalledTimes(1);
  });
});
