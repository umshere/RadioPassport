import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Station } from "~/types/radio";

const lookupStation = vi.fn<[string], Promise<Station | null>>();
vi.mock("~/services/station/lookup.server", async (importOriginal) => {
  const real = await importOriginal<typeof import("~/services/station/lookup.server")>();
  return { ...real, lookupStation: (uuid: string) => lookupStation(uuid) };
});

const root = resolve(__dirname, "../..");
vi.mock("~/services/ticket/ticketAssets.server", async (importOriginal) => {
  const real = await importOriginal<typeof import("~/services/ticket/ticketAssets.server")>();
  return {
    ...real,
    loadTicketAssets: async () => ({
      fonts: real.TICKET_FONT_FILES.map(({ file, ...font }) => ({ ...font, data: readFileSync(resolve(root, `public${file}`)) })),
      keeper: null,
    }),
  };
});

import { loader as castArt } from "~/routes/cast-art.$uuid";
import { CAST_ART_SAFE, CAST_ART_SIZE } from "~/services/cast/castArt.server";
import {
  castArtName,
  castArtNameSize,
  castArtPlaceLine,
  castArtSafeText,
  fetchStationLogo,
  isFetchableLogoUrl,
  sniffLogoType,
} from "~/services/cast/castArtSource.server";
import { castArtPath } from "~/utils/castMedia";

const UUID = "8a1b2c3d-1111-2222-3333-444455556666";
const ARTWORK = readFileSync(resolve(root, "public/icons/artwork-512.png"));
const station = {
  uuid: UUID,
  name: "Radio Beat Malayalam",
  url: "",
  streamUrl: "https://stream.example/beat",
  favicon: "https://www.radiobeat.in/logo.png",
  city: "Kochi",
  state: "Kerala",
  country: "India",
  language: "malayalam",
  bitrate: 128,
  codec: "MP3",
  tags: null,
} as Station;

function args(url: string, params: Record<string, string>) {
  return { request: new Request(url), params, context: {} } as never;
}

function pngSize(bytes: Uint8Array) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  return { width: view.getUint32(16), height: view.getUint32(20) };
}

describe("cast art: the TV picture", () => {
  const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
    const href = String(input);
    if (href.endsWith("/icons/artwork-512.png") || href === "https://www.radiobeat.in/logo.png") {
      return new Response(ARTWORK, { status: 200, headers: { "content-type": "image/png" } });
    }
    return new Response("no", { status: 404 });
  });

  beforeEach(() => {
    lookupStation.mockReset();
    fetchMock.mockClear();
    vi.stubGlobal("fetch", fetchMock);
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("draws a 1280×720 PNG with the station's logo for a known station", async () => {
    lookupStation.mockResolvedValue(station);
    const res: Response = await castArt(args(`https://elsewheremusic.com${castArtPath(UUID)}`, { uuid: `${UUID}.png` }));
    expect(res.status).toBe(200);
    expect(res.headers.get("Content-Type")).toBe("image/png");
    expect(pngSize(new Uint8Array(await res.arrayBuffer()))).toEqual({ width: 1280, height: 720 });
    expect(fetchMock.mock.calls.map(([url]) => String(url))).toContain("https://www.radiobeat.in/logo.png");
  }, 30_000);

  it("draws a station with no logo too (name and place on the card, not the seal alone)", async () => {
    lookupStation.mockResolvedValue({ ...station, favicon: "", name: "Exclusively Michael Jackson ", city: null, state: "Dubai, ", country: "The United Arab Emirates" });
    const res: Response = await castArt(args(`https://elsewheremusic.com${castArtPath(UUID)}`, { uuid: UUID }));
    expect(res.status).toBe(200);
    expect(pngSize(new Uint8Array(await res.arrayBuffer()))).toEqual({ width: 1280, height: 720 });
  }, 30_000);

  it("falls back to the Elsewhere artwork for a bad id or an unknown station, and lets no cache keep that", async () => {
    const bad: Response = await castArt(args("https://elsewheremusic.com/cast-art/nope.png", { uuid: "nope.png" }));
    expect(bad.status).toBe(302);
    expect(bad.headers.get("Location")).toBe("/icons/artwork-512.png");
    expect(bad.headers.get("Cache-Control")).toBe("no-store");
    lookupStation.mockResolvedValue(null);
    const missing: Response = await castArt(args(`https://elsewheremusic.com${castArtPath(UUID)}`, { uuid: UUID }));
    expect(missing.status).toBe(302);
  });
});

describe("cast art: what goes on it", () => {
  it("writes the place short, in Latin letters only, never cut mid-word", () => {
    expect(castArtPlaceLine("Kochi", "India")).toBe("KOCHI · INDIA");
    expect(castArtPlaceLine("India", "India")).toBe("INDIA");
    expect(castArtPlaceLine("Dubai, ", "The United Arab Emirates")).toBe("DUBAI · UAE");
    expect(castArtPlaceLine("New York", "The United States Of America")).toBe("NEW YORK · USA");
    expect(castArtPlaceLine("Glasgow", "The United Kingdom Of Great Britain And Northern Ireland")).toBe("GLASGOW · UK");
    expect(castArtPlaceLine("Llanfairpwllgwyngyll Village", "Saint Vincent and the Grenadines")).toBe(
      "SAINT VINCENT AND THE GRENADINES",
    );
    expect(castArtPlaceLine("കൊച്ചി", "India")).toBe("INDIA");
    expect(castArtPlaceLine("", "")).toBe("LIVE ELSEWHERE");
  });

  it("prints the station's name, tidied, cut at a word when very long", () => {
    expect(castArtName("Exclusively  Michael Jackson ")).toBe("Exclusively Michael Jackson");
    const long = castArtName(
      "# TOP 100 DJ CHARTS - DJ REMIX & CHARTS RADIO @ TikTok Charts, Electronic Music, EDM, House, Deep House",
    );
    expect(long.length).toBeLessThanOrEqual(53);
    expect(long.endsWith("…")).toBe(true);
    expect(long).not.toMatch(/\s…$/);
    expect(castArtNameSize("Radio Beat")).toBeGreaterThan(castArtNameSize("Exclusively Michael Jackson"));
    expect(castArtSafeText("Radio Beat Malayalam")).toBe(true);
    expect(castArtSafeText("റേഡിയോ")).toBe(false);
  });

  it("keeps every mark in a centred 500px column above the receiver's bottom bar", () => {
    expect(CAST_ART_SAFE.width).toBeLessThanOrEqual(CAST_ART_SIZE.height);
    expect(CAST_ART_SAFE.bottom).toBeLessThanOrEqual(CAST_ART_SIZE.height * 0.7);
  });

  it("fetches logos only from public HTTPS hosts", () => {
    expect(isFetchableLogoUrl("https://www.radiobeat.in/logo.png")).toBe(true);
    expect(isFetchableLogoUrl("http://cdn.example.com/logo.png")).toBe(true);
    for (const url of [
      "",
      null,
      "https://10.0.0.1/logo.png",
      "https://localhost/logo.png",
      "https://printer.local/logo.png",
      "https://[::1]/logo.png",
      "https://cdn.example.com:8443/logo.png",
      "https://user:pw@cdn.example.com/logo.png",
      "ftp://cdn.example.com/logo.png",
    ]) {
      expect(isFetchableLogoUrl(url)).toBe(false);
    }
  });

  it("keeps PNG and JPEG logos only, by their bytes", async () => {
    expect(sniffLogoType(new Uint8Array(ARTWORK))).toBe("image/png");
    expect(sniffLogoType(new Uint8Array([0xff, 0xd8, 0xff, 0xe0]))).toBe("image/jpeg");
    expect(sniffLogoType(new TextEncoder().encode("<svg></svg>"))).toBeNull();
    const svg = vi.fn(async () => new Response("<svg/>", { status: 200 }));
    expect(await fetchStationLogo("https://a.example/logo.svg", svg as never)).toBeNull();
    const refused = vi.fn(async () => new Response("", { status: 200 }));
    expect(await fetchStationLogo("https://10.0.0.1/logo.png", refused as never)).toBeNull();
    expect(refused).not.toHaveBeenCalled();
  });

  it("discards a logo stream that grows past the byte cap without a length header", async () => {
    const cancel = vi.fn();
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        controller.enqueue(new Uint8Array(800_000));
        controller.enqueue(new Uint8Array(800_000));
      },
      cancel,
    });
    const image = vi.fn(async () => new Response(body));
    expect(await fetchStationLogo("https://a.example/logo.png", image as never)).toBeNull();
    expect(cancel).toHaveBeenCalledOnce();
  });
});
