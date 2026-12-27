import { afterEach, describe, expect, it, vi } from "vitest";
import { loader } from "~/routes/api.now-playing";

vi.mock("~/services/keeper/icyClassifier.server", () => ({
  classifyIcyStreamTitle: vi.fn(async () => ({ isRealSong: true, isNewSong: true, worthNote: false })),
}));

function loadMetadata() {
  const request = new Request("https://elsewheremusic.com/api/now-playing?url=https://station.example/live");
  return loader({ request } as never);
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe("now-playing ICY reads", () => {
  it("reads a fragmented ICY block and cancels the open stream", async () => {
    const text = new TextEncoder().encode("StreamTitle='Fixture Artist - Fixture Song';");
    const length = Math.ceil(text.length / 16);
    const payload = new Uint8Array(length * 16);
    payload.set(text);
    const cancel = vi.fn();
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        controller.enqueue(new Uint8Array([1, 2]));
        controller.enqueue(new Uint8Array([3, 4, length]));
        controller.enqueue(payload.subarray(0, 8));
        controller.enqueue(payload.subarray(8));
      },
      cancel,
    });
    vi.stubGlobal("fetch", vi.fn(async () => new Response(body, { headers: { "icy-metaint": "4" } })));

    const response = await loadMetadata();
    expect(await response.json()).toMatchObject({
      status: "ok",
      track: { raw: "Fixture Artist - Fixture Song", title: "Fixture Song", artist: "Fixture Artist" },
    });
    expect(response.headers.get("cache-control")).toContain("s-maxage=15");
    expect(cancel).toHaveBeenCalledOnce();
  });

  it.each(["0", "65537", "4x"])("discards a body with an invalid interval of %s", async (interval) => {
    const cancel = vi.fn();
    const body = new ReadableStream<Uint8Array>({ cancel });
    vi.stubGlobal("fetch", vi.fn(async () => new Response(body, { headers: { "icy-metaint": interval } })));

    expect(await (await loadMetadata()).json()).toMatchObject({ status: "empty" });
    expect(cancel).toHaveBeenCalledOnce();
  });

  it("cancels a stalled body when the read deadline expires", async () => {
    vi.useFakeTimers();
    const cancel = vi.fn();
    const body = new ReadableStream<Uint8Array>({ cancel });
    vi.stubGlobal("fetch", vi.fn(async () => new Response(body, { headers: { "icy-metaint": "4" } })));

    const pending = loadMetadata();
    await vi.advanceTimersByTimeAsync(8000);
    expect(await (await pending).json()).toMatchObject({ status: "error", reason: "Stream metadata timed out." });
    expect(cancel).toHaveBeenCalledOnce();
  });
});
