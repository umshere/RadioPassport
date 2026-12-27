import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  ROOM_CODE_RE,
  ROOM_MAX_BYTES,
  constantTimeEqual,
  devResetRooms,
  generateHostToken,
  generateRoomCode,
  isValidRoomCode,
  normalizeRoomStation,
  parseClientRoomMessage,
  roomClientId,
  sha256Hex,
  type ListenRoomStation,
} from "~/services/room/listenRoomProtocol";
import { action as createRoomAction, loader as createRoomLoader } from "~/routes/api.listen-room";
import { action as roomCodeAction, loader as roomCodeLoader } from "~/routes/api.listen-room.$code";
import { loader as roomPageLoader, meta as roomPageMeta } from "~/routes/r.$code";

const STATION_A: ListenRoomStation = {
  uuid: "11111111-1111-4111-8111-111111111111",
  name: "Antena 1 Lisbon",
  url: "https://stream.example.com/lisbon.mp3",
  streamUrl: "https://stream.example.com/lisbon.mp3",
  city: "Lisbon",
  state: null,
  country: "Portugal",
  longitude: -9.1393,
  language: "Portuguese",
  bitrate: 128,
  codec: "MP3",
  tags: "news,music",
};

const STATION_B: ListenRoomStation = {
  uuid: "22222222-2222-4222-8222-222222222222",
  name: "Radio Dakar",
  url: "https://stream.example.com/dakar.mp3",
  city: "Dakar",
  country: "Senegal",
  longitude: -17.4677,
};

const BANNED_WORDS = ["discover", "seamless", "ai-powered", "widget", "playlist", "unlock", "explore"];
const FORBIDDEN_META = ["now playing", "right now", "on air"];

function metaText(tags: Array<Record<string, unknown>>): string {
  return tags
    .map((tag) => [tag.title, tag.content].filter((v) => typeof v === "string").join(" "))
    .join(" ")
    .toLowerCase();
}

describe("listenRoomProtocol", () => {
  beforeEach(() => {
    devResetRooms();
  });

  it("validates room codes strictly", () => {
    expect(isValidRoomCode("lisbon-4k9a")).toBe(true);
    expect(isValidRoomCode("ab12")).toBe(true);
    expect(isValidRoomCode("abc")).toBe(false);
    expect(isValidRoomCode("-bad-code")).toBe(false);
    expect(isValidRoomCode("bad-code-")).toBe(false);
    expect(isValidRoomCode("UPPER-CASE")).toBe(false);
    expect(isValidRoomCode("bad code")).toBe(false);
    expect(isValidRoomCode("a".repeat(25))).toBe(false);
    expect(isValidRoomCode(123)).toBe(false);
  });

  it("generates room codes matching ROOM_CODE_RE for any hint", () => {
    for (const hint of ["Lisbon", "São Paulo", "東京", "", null, "Very Long City Name With Spaces"]) {
      const code = generateRoomCode(hint);
      expect(code).toMatch(ROOM_CODE_RE);
      expect(isValidRoomCode(code)).toBe(true);
    }
    expect(generateRoomCode("The Russian Federation")).toMatch(/^russia-[a-z2-9]{4}$/);
    expect(generateRoomCode("United States of America")).toMatch(/^usa-[a-z2-9]{4}$/);
    expect(generateHostToken()).toHaveLength(32);
  });

  it("normalizes stations and drops invalid or oversized fields", () => {
    const normalized = normalizeRoomStation({
      uuid: STATION_A.uuid,
      name: "  Antena 1 Lisbon  ",
      url: "",
      streamUrl: " https://stream.example.com/live.mp3 ",
      country: "Portugal",
      city: "x".repeat(200),
      longitude: 999,
      bitrate: -10,
      extraSecret: "should-not-persist",
    });
    expect(normalized).not.toBeNull();
    expect(normalized?.name).toBe("Antena 1 Lisbon");
    expect(normalized?.url).toBe("https://stream.example.com/live.mp3");
    expect(normalized?.city).toHaveLength(120);
    expect(normalized?.longitude).toBeUndefined();
    expect(normalized?.bitrate).toBeUndefined();
    expect((normalized as Record<string, unknown>).extraSecret).toBeUndefined();

    expect(normalizeRoomStation({ uuid: "not-a-uuid", name: "X", url: "https://a.test/s" })).toBeNull();
    expect(normalizeRoomStation({ uuid: STATION_A.uuid, name: " ", url: "https://a.test/s" })).toBeNull();
    expect(normalizeRoomStation({ uuid: STATION_A.uuid, name: "X", url: "ftp://invalid" })).toBeNull();
  });

  it("carries supplied station fields, preserving false and zero, and never fabricates missing coordinates", () => {
    expect(normalizeRoomStation({ ...STATION_A, latitude: 0, countryCode: " pt ", hls: false }))
      .toMatchObject({ latitude: 0, countryCode: "PT", hls: false });
    for (const latitude of [91, -90.01, NaN, Infinity, "38.7", undefined]) {
      const clean = normalizeRoomStation({ ...STATION_A, latitude, countryCode: "PRT", hls: 1 });
      expect(clean?.latitude).toBeUndefined();
      expect(clean?.countryCode).toBeUndefined();
      expect(clean?.hls).toBeUndefined();
    }
    expect(normalizeRoomStation({ ...STATION_A, latitude: null })).toMatchObject({ latitude: null });
  });

  it("keeps client IDs optional and bounded", () => {
    const id = crypto.randomUUID();
    expect(roomClientId(new URL("https://do/ws?clientId=" + id))).toBe(id);
    for (const value of ["", "x".repeat(65), "bad%20identifier"]) {
      expect(roomClientId(new URL("https://do/ws?clientId=" + value))).toBeNull();
    }
  });

  it("accepts exactly 16 KiB of UTF-8 and rejects the first extra byte", () => {
    const ping = JSON.stringify({ type: "ping", extra: "界" });
    const boundary = ping + " ".repeat(ROOM_MAX_BYTES - new TextEncoder().encode(ping).byteLength);
    expect(parseClientRoomMessage(boundary)).toEqual({ type: "ping" });
    expect(parseClientRoomMessage(boundary + " ")).toBeNull();
  });

  it("parses client room messages", () => {
    expect(parseClientRoomMessage('{"type":"ping"}')).toEqual({ type: "ping" });
    expect(parseClientRoomMessage({ type: "ping" })).toEqual({ type: "ping" });

    const tune = parseClientRoomMessage(
      JSON.stringify({ type: "tune", hostToken: "secret-token", station: STATION_B }),
    );
    expect(tune).toEqual({
      type: "tune",
      hostToken: "secret-token",
      station: expect.objectContaining({ uuid: STATION_B.uuid, name: STATION_B.name }),
    });

    expect(parseClientRoomMessage("{bad-json")).toBeNull();
    expect(parseClientRoomMessage({ type: "tune", hostToken: "", station: STATION_B })).toBeNull();
    expect(parseClientRoomMessage({ type: "unknown" })).toBeNull();
  });

  it("hashes with sha256Hex and compares in constant time", async () => {
    const hashA = await sha256Hex("token-alpha");
    const hashB = await sha256Hex("token-alpha");
    const hashC = await sha256Hex("token-bravo");
    expect(hashA).toMatch(/^[0-9a-f]{64}$/);
    expect(constantTimeEqual(hashA, hashB)).toBe(true);
    expect(constantTimeEqual(hashA, hashC)).toBe(false);
    expect(constantTimeEqual(hashA, hashA.slice(0, 10))).toBe(false);
  });
});

describe("listen room API routes", () => {
  beforeEach(() => {
    devResetRooms();
  });

  it("rejects GET on /api/listen-room", () => {
    const res = createRoomLoader();
    expect(res.status).toBe(405);
  });

  it("applies the public byte limit even for streamed requests without Content-Length", async () => {
    for (const action of [createRoomAction, roomCodeAction]) {
      const cancel = vi.fn();
      const body = new ReadableStream({
        start(controller) {
          controller.enqueue(new TextEncoder().encode('{"data":"'));
          controller.enqueue(new TextEncoder().encode("界".repeat(6000)));
        },
        cancel,
      });
      const request = new Request("https://elsewheremusic.com/api/listen-room", {
        method: "POST", body, duplex: "half",
      } as RequestInit);
      const response = await action({ request, params: { code: "lisbon-4k9a" }, context: {} } as never);
      expect(response.status).toBe(413);
      expect(cancel).toHaveBeenCalledOnce();
    }
  });

  it("creates, reads, and tunes a room with hostToken checks", async () => {
    const createRes = await createRoomAction({
      request: new Request("https://elsewheremusic.com/api/listen-room", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ station: STATION_A }),
      }),
      params: {},
      context: {},
    } as never);
    expect(createRes.status).toBe(200);
    const created = (await createRes.json()) as {
      code: string;
      hostToken: string;
      path: string;
      room: { code: string; station: ListenRoomStation; listeners: number };
    };
    expect(isValidRoomCode(created.code)).toBe(true);
    expect(created.hostToken).toHaveLength(32);
    expect(created.path).toBe(`/r/${created.code}`);
    expect(created.room.station.uuid).toBe(STATION_A.uuid);

    const getRes = await roomCodeLoader({
      request: new Request(`https://elsewheremusic.com/api/listen-room/${created.code}`),
      params: { code: created.code },
      context: {},
    } as never);
    expect(getRes.status).toBe(200);
    const fetched = (await getRes.json()) as { room: { station: ListenRoomStation } };
    expect(fetched.room.station.uuid).toBe(STATION_A.uuid);

    const wrongTokenRes = await roomCodeAction({
      request: new Request(`https://elsewheremusic.com/api/listen-room/${created.code}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ hostToken: "wrong-token", station: STATION_B }),
      }),
      params: { code: created.code },
      context: {},
    } as never);
    expect(wrongTokenRes.status).toBe(403);

    const tuneRes = await roomCodeAction({
      request: new Request(`https://elsewheremusic.com/api/listen-room/${created.code}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ hostToken: created.hostToken, station: STATION_B }),
      }),
      params: { code: created.code },
      context: {},
    } as never);
    expect(tuneRes.status).toBe(200);
    const tuned = (await tuneRes.json()) as { room: { station: ListenRoomStation } };
    expect(tuned.room.station.uuid).toBe(STATION_B.uuid);
  });

  it("returns 404 for missing and invalid room codes", async () => {
    const missingRes = await roomCodeLoader({
      request: new Request("https://elsewheremusic.com/api/listen-room/missing-4k9a"),
      params: { code: "missing-4k9a" },
      context: {},
    } as never);
    expect(missingRes.status).toBe(404);

    const invalidRes = await roomCodeLoader({
      request: new Request("https://elsewheremusic.com/api/listen-room/!!"),
      params: { code: "!!" },
      context: {},
    } as never);
    expect(invalidRes.status).toBe(404);
  });
});

describe("r.$code route", () => {
  beforeEach(() => {
    devResetRooms();
  });

  it("returns open room metadata without forbidden phrases or banned words", async () => {
    const createRes = await createRoomAction({
      request: new Request("https://elsewheremusic.com/api/listen-room", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ station: STATION_A }),
      }),
      params: {},
      context: {},
    } as never);
    const { code } = (await createRes.json()) as { code: string };

    const res = await roomPageLoader({
      request: new Request(`https://elsewheremusic.com/r/${code}`),
      params: { code },
      context: {},
    } as never);
    expect(res.status).toBe(200);
    const data = await res.json();
    expect(data.room?.station.uuid).toBe(STATION_A.uuid);

    const tags = roomPageMeta({ data } as never) as Array<Record<string, unknown>>;
    expect(tags.find((t) => t.property === "og:title")?.content).toBe(
      "Antena 1 Lisbon · Listen together · Elsewhere",
    );
    expect(tags.find((t) => t.property === "og:image")?.content).toBe(
      `https://elsewheremusic.com/ticket/${STATION_A.uuid}.png`,
    );
    expect(tags.find((t) => t.name === "twitter:card")?.content).toBe("summary_large_image");

    const combined = metaText(tags);
    for (const phrase of FORBIDDEN_META) {
      expect(combined).not.toContain(phrase);
    }
    for (const word of BANNED_WORDS) {
      expect(combined).not.toContain(word);
    }
  });

  it("falls back calmly to the house card when room is missing", async () => {
    const res = await roomPageLoader({
      request: new Request("https://elsewheremusic.com/r/closed-4k9a"),
      params: { code: "closed-4k9a" },
      context: {},
    } as never);
    expect(res.status).toBe(200);
    const data = await res.json();
    expect(data.room).toBeNull();

    const tags = roomPageMeta({ data } as never) as Array<Record<string, unknown>>;
    expect(tags.find((t) => t.property === "og:image")?.content).toBe(
      "https://elsewheremusic.com/elsewhere-og.jpg",
    );
  });

  it("declares explicit button types in created components", () => {
    for (const rel of ["app/components/share/ListenRoomBar.tsx", "app/routes/r.$code.tsx", "app/components/desk/DeskPlace.tsx"]) {
      const src = readFileSync(resolve(process.cwd(), rel), "utf8");
      for (const match of src.matchAll(/<button\b([^>]*)>/gs)) {
        expect(match[1] ?? "").toMatch(/\btype=/);
      }
    }
  });

  it("exposes QR toggle, native Share, 1-tap Desk live room QR, and 1-tap /r/ join", () => {
    const bar = readFileSync(resolve(process.cwd(), "app/components/share/ListenRoomBar.tsx"), "utf8");
    const desk = readFileSync(resolve(process.cwd(), "app/components/desk/DeskPlace.tsx"), "utf8");
    const page = readFileSync(resolve(process.cwd(), "app/routes/r.$code.tsx"), "utf8");
    const icons = readFileSync(resolve(process.cwd(), "app/components/share/RoomIcons.tsx"), "utf8");
    expect(bar).toContain("TicketQr");
    expect(bar).toContain("SignalTableIcon");
    expect(bar).toContain("navigator.share");
    expect(desk).toContain("useListenRoomStore");
    expect(desk).toContain("SignalTableIcon");
    expect(desk).toContain("TICKET_VOICE.listenTogether");
    expect(desk).toContain('open(station, hour?.clock ?? null, "room")');
    expect(page).toContain("startStation(");
    expect(page).toContain("joinRoom(code)");
    expect(page).toContain('navigate("/", { replace: true })');
    expect(icons).toContain("SignalTableIcon");
    expect(icons).toContain("InvitePassIcon");
    expect(icons).toContain("QrStampIcon");
    expect(icons).toContain("StepOutIcon");
    const dock = readFileSync(resolve(process.cwd(), "app/components/PlayerDock.tsx"), "utf8");
    expect(dock).toContain("rp-dock-room");
    expect(dock).toContain("ew-dock-share-group");
    expect(dock).toContain("openLiveRoom");
    expect(dock).not.toContain("Keeper");
  });
});
