import type { DatabaseSync } from "node:sqlite";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ROOM_TTL_MS } from "~/services/room/listenRoomProtocol";

// Node 22 exposes SQLite as a built-in. Keep the rest of the suite runnable on older Node versions.
const sqlite = process.getBuiltinModule?.("node:sqlite");

// Only the Worker host is simulated. Execute the DO's actual SQL against an
// isolated in-memory database, including reconstruction with pre-existing rows.
vi.mock("cloudflare:workers", () => ({
  DurableObject: class {
    constructor(protected ctx: unknown) {}
  },
}));

type Room = {
  fetch(request: Request): Promise<Response>;
  alarm(): Promise<void>;
  webSocketClose(ws: unknown): void;
  webSocketMessage(ws: unknown, message: string): Promise<void>;
};

const { ListenRoomDO } = await vi.importActual<{
  ListenRoomDO: new (ctx: unknown, env: object) => Room;
}>("../../server/cloudflare/listenRoom.do");

const station = { uuid: "ew-curated-lisbon", name: "Lisbon", country: "Portugal", url: "https://example.test/live" };
const initial = { code: "lisbon-abc2", station };
const post = (path: string, body: unknown) => new Request("https://do/" + path, {
  method: "POST", body: JSON.stringify(body),
});

function socket(id?: string) {
  return {
    tags: id ? [id] : [],
    readyState: WebSocket.OPEN as number,
    send: vi.fn(),
    close: vi.fn(function (this: { readyState: number }) { this.readyState = WebSocket.CLOSING; }),
  };
}

function roomFixture(db: DatabaseSync) {
  const sockets: ReturnType<typeof socket>[] = [];
  const ctx = {
    storage: {
      sql: {
        exec(query: string, ...args: (string | number)[]) {
          const rows = db.prepare(query).all(...args);
          return { toArray: () => rows };
        },
      },
      setAlarm: vi.fn(async (_time: number) => {}),
    },
    blockConcurrencyWhile: <T>(run: () => Promise<T>) => run(),
    getWebSockets: () => sockets,
    getTags: (ws: ReturnType<typeof socket>) => ws.tags,
    setWebSocketAutoResponse: vi.fn(),
  };
  const room = new ListenRoomDO(ctx, {});
  const state = async () => (await room.fetch(new Request("https://do/state"))).json();
  return { room, ctx, sockets, state };
}

describe.skipIf(!sqlite)("ListenRoomDO", () => {
  let db: DatabaseSync;

  beforeEach(() => {
    vi.stubGlobal("WebSocketRequestResponsePair", class {
      constructor(readonly request: string, readonly response: string) {}
    });
    vi.spyOn(Date, "now").mockReturnValue(1000);
    db = new sqlite!.DatabaseSync(":memory:");
  });

  afterEach(() => {
    db.close();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it("admits just one init, preserves its host across wake, and advances revisions even in one millisecond", async () => {
    const { room, ctx } = roomFixture(db);
    const responses = await Promise.all([room.fetch(post("init", initial)), room.fetch(post("init", initial))]);
    expect(responses.map((r) => r.status).sort()).toEqual([200, 409]);
    const created = await responses.find((r) => r.ok)!.json();
    expect(ctx.storage.setAlarm).toHaveBeenCalledTimes(1);
    const awake = new ListenRoomDO(ctx, {});
    const tune = { hostToken: created.hostToken, station: { ...station, latitude: 0, countryCode: "pt", hls: false } };
    const updated = await (await awake.fetch(post("tune", tune))).json();
    expect(updated.room.updatedAt).toBe(created.room.updatedAt + 1);
    expect(updated.room.station).toMatchObject({ latitude: 0, countryCode: "PT", hls: false });
    const other = await awake.fetch(post("tune", { ...tune, hostToken: "other" }));
    expect(other.status).toBe(403);
  });

  it("counts overlapping sessions once, keeps legacy clients, and leaves the station revision alone", async () => {
    const { room, ctx, sockets, state } = roomFixture(db);
    const created = await (await room.fetch(post("init", initial))).json();
    const first = socket("client-1");
    const retry = socket("client-1");
    sockets.push(first, retry, socket("client-2"), socket(), socket());
    expect((await state()).room).toMatchObject({ listeners: 4, updatedAt: created.room.updatedAt });
    room.webSocketClose(first);
    expect(JSON.parse(retry.send.mock.calls[0]![0]).room).toMatchObject({
      listeners: 4, updatedAt: created.room.updatedAt,
    });
    expect(ctx.setWebSocketAutoResponse).toHaveBeenCalledWith({
      request: '{"type":"ping"}', response: '{"type":"pong"}',
    });
    await room.webSocketMessage(retry, '{ "type" : "ping" }');
    expect(retry.send).toHaveBeenLastCalledWith('{"type":"pong"}');
  });

  it("reschedules early alarms, then closes connected clients and deletes expired state", async () => {
    const { room, ctx, sockets } = roomFixture(db);
    await room.fetch(post("init", initial));
    const ws = socket();
    sockets.push(ws);
    ctx.storage.setAlarm.mockClear();
    await room.alarm();
    expect(ctx.storage.setAlarm).toHaveBeenCalledWith(1000 + ROOM_TTL_MS);
    expect(ws.close).not.toHaveBeenCalled();
    vi.mocked(Date.now).mockReturnValue(1000 + ROOM_TTL_MS);
    await room.alarm();
    expect(ws.close).toHaveBeenCalledWith(4001, "room_expired");
    expect(db.prepare("SELECT * FROM room_state").all()).toEqual([]);
    expect((await room.fetch(post("init", initial))).status).toBe(200);
  });

  it("reclaims a legacy expired row on wake even when its alarm has already fired", async () => {
    const { room, ctx, sockets } = roomFixture(db);
    await room.fetch(post("init", initial));
    const stale = socket();
    sockets.push(stale);
    vi.mocked(Date.now).mockReturnValue(1000 + ROOM_TTL_MS);
    const awake = new ListenRoomDO(ctx, {});
    expect(db.prepare("SELECT * FROM room_state").all()).toEqual([]);
    expect(stale.close).toHaveBeenCalledWith(4001, "room_expired");
    const created = await (await awake.fetch(post("init", initial))).json();
    await awake.fetch(post("tune", { hostToken: created.hostToken, station }));
    expect(stale.send).not.toHaveBeenCalled();
  });

  it("caps both internal POSTs and WS text before parsing multibyte messages", async () => {
    const { room } = roomFixture(db);
    const padding = "界".repeat(6000);
    for (const path of ["init", "tune"]) {
      expect((await room.fetch(post(path, { ...initial, padding }))).status).toBe(413);
    }
    const ws = socket();
    await room.webSocketMessage(ws, JSON.stringify({ type: "ping", padding }));
    expect(ws.send).toHaveBeenCalledWith('{"type":"error","message":"invalid_message"}');
  });
});
