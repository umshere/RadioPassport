import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useListenRoomStore } from "~/state/listenRoomStore";

const station = {
  uuid: "ew-curated-lisbon", name: "Lisbon", url: "https://example.test/live", country: "Portugal",
  latitude: 0, countryCode: "PT", hls: false,
};
const room = { code: "lisbon-abc2", station, listeners: 1, updatedAt: 10 };
const sockets: TestSocket[] = [];

class TestSocket {
  static OPEN = 1;
  readyState = TestSocket.OPEN;
  onopen?: () => void;
  onmessage?: (event: { data: string }) => void;
  onclose?: (event: { code: number }) => void;
  send = vi.fn();
  close = vi.fn();
  constructor(readonly url: string) {
    sockets.push(this);
  }
  receive(snapshot: typeof room) {
    this.onmessage?.({ data: JSON.stringify({ type: "state", room: snapshot }) });
  }
}

describe("Listen Together Web sessions", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.stubGlobal("window", { location: new URL("https://example.test/"), crypto });
    vi.stubGlobal("WebSocket", TestSocket);
    vi.stubGlobal("fetch", vi.fn(async () => Response.json({ code: room.code, hostToken: "host", room })));
  });

  afterEach(() => {
    useListenRoomStore.getState().leaveRoom();
    sockets.length = 0;
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it("keeps station fields through host creation and tune", async () => {
    await useListenRoomStore.getState().startHostRoom(station);
    const body = vi.mocked(fetch).mock.calls[0]![1]?.body;
    expect(JSON.parse(String(body)).station).toMatchObject(station);
    const tuned = { ...station, uuid: "ew-curated-porto", latitude: 41.2, hls: true };
    await useListenRoomStore.getState().syncHostStation(tuned);
    expect(JSON.parse(sockets[0]!.send.mock.calls[0]![0]).station).toMatchObject(tuned);
  });

  it("reuses the ID on retry, ignores stale events, updates counts only at equal revisions and stops on expiry", async () => {
    await useListenRoomStore.getState().joinRoom(room.code);
    const first = sockets[0]!;
    first.onopen?.();
    const id = new URL(first.url).searchParams.get("clientId");
    expect(id).toBeTruthy();
    first.onclose?.({ code: 1006 });
    vi.advanceTimersByTime(1000);
    const retry = sockets[1]!;
    retry.onopen?.();
    expect(new URL(retry.url).searchParams.get("clientId")).toBe(id);
    const next = { ...room, station: { ...station, uuid: "ew-curated-porto" }, updatedAt: 11 };
    retry.receive(next);
    const current = useListenRoomStore.getState().station;
    retry.receive({ ...next, listeners: 3 });
    retry.receive(room);
    first.receive({ ...room, updatedAt: 12 });
    expect(useListenRoomStore.getState().station).toBe(current);
    expect(useListenRoomStore.getState().listeners).toBe(3);
    retry.onclose?.({ code: 4001 });
    vi.advanceTimersByTime(30_000);
    expect(sockets).toHaveLength(2);
    expect(useListenRoomStore.getState().status).toBe("ended");
    await useListenRoomStore.getState().joinRoom(room.code);
    expect(new URL(sockets[2]!.url).searchParams.get("clientId")).not.toBe(id);
  });
});
