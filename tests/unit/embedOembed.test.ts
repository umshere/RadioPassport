import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { afterEach, describe, expect, it, vi } from "vitest";
import {
  buildEmbedIframeHtml,
  buildOEmbedResponse,
  clampEmbedSize,
  DEFAULT_EMBED_HEIGHT,
  DEFAULT_EMBED_WIDTH,
  extractEmbedStationUuid,
} from "~/services/embed/oembed.server";
import { embedStatusText } from "~/components/embed/EmbedPlayer";
import { loader as oembedLoader } from "~/routes/api.oembed";
import { loader as aliasLoader } from "~/routes/oembed";
import * as lookupModule from "~/services/station/lookup.server";
import type { Station } from "~/types/radio";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");
const UUID = "960a0d6a-0601-11e8-ae97-52543be04c81";

const SAMPLE_STATION: Station = {
  uuid: UUID,
  name: 'FIP "Live" <Paris>',
  url: "https://icecast.radiofrance.fr/fip-midfi.mp3",
  streamUrl: "https://icecast.radiofrance.fr/fip-midfi.mp3",
  country: "France",
  city: "Paris",
  state: null,
  favicon: "",
  bitrate: 128,
  codec: "MP3",
  tags: "eclectic,jazz",
  language: "French",
};

afterEach(() => {
  vi.restoreAllMocks();
});

describe("embeddable station player and oEmbed", () => {
  it("extracts station UUIDs from ticket, embed, home, and desk URLs", () => {
    expect(extractEmbedStationUuid(`https://elsewheremusic.com/t/${UUID}`)).toBe(UUID);
    expect(extractEmbedStationUuid(`https://elsewheremusic.com/embed/${UUID}`)).toBe(UUID);
    expect(extractEmbedStationUuid(`https://elsewheremusic.com/?tune=${UUID}`)).toBe(UUID);
    expect(extractEmbedStationUuid(`https://elsewheremusic.com/listen?tune=${UUID}`)).toBe(UUID);
    expect(extractEmbedStationUuid(`https://radio-passport-preview.vercel.app/t/${UUID}`)).toBe(UUID);
    expect(extractEmbedStationUuid(`https://evil.example.com/t/${UUID}`)).toBeNull();
    expect(extractEmbedStationUuid("https://elsewheremusic.com/t/not-a-uuid")).toBeNull();
    expect(extractEmbedStationUuid("not a url")).toBeNull();
  });

  it("clamps requested oEmbed dimensions without exceeding maxwidth/maxheight", () => {
    expect(clampEmbedSize(null, DEFAULT_EMBED_WIDTH, 280, 640)).toBe(DEFAULT_EMBED_WIDTH);
    expect(clampEmbedSize("240", DEFAULT_EMBED_WIDTH, 280, 640)).toBe(240);
    expect(clampEmbedSize("1200", DEFAULT_EMBED_WIDTH, 280, 640)).toBe(640);
    expect(clampEmbedSize("360", DEFAULT_EMBED_WIDTH, 280, 640)).toBe(360);
  });

  it("escapes HTML attributes in generated oEmbed iframe markup", () => {
    const html = buildEmbedIframeHtml({
      origin: "https://elsewheremusic.com",
      uuid: UUID,
      title: SAMPLE_STATION.name,
      width: 480,
      height: 120,
    });
    expect(html).toContain(`src="https://elsewheremusic.com/embed/${UUID}"`);
    expect(html).toContain('title="FIP &quot;Live&quot; &lt;Paris&gt;"');
    expect(html).toContain('width="480" height="120"');
  });

  it("returns oEmbed 1.0 JSON on /api/oembed and exposes /oembed alias", async () => {
    expect(aliasLoader).toBe(oembedLoader);

    const badUrl = await oembedLoader({
      request: new Request("https://elsewheremusic.com/api/oembed?url=https://example.com/foo"),
      params: {},
      context: {},
    });
    expect(badUrl.status).toBe(400);

    const xml = await oembedLoader({
      request: new Request(
        `https://elsewheremusic.com/api/oembed?url=${encodeURIComponent(`https://elsewheremusic.com/t/${UUID}`)}&format=xml`
      ),
      params: {},
      context: {},
    });
    expect(xml.status).toBe(501);

    vi.spyOn(lookupModule, "lookupStation").mockResolvedValueOnce(null);
    const missing = await oembedLoader({
      request: new Request(
        `https://elsewheremusic.com/api/oembed?url=${encodeURIComponent(`https://elsewheremusic.com/t/${UUID}`)}`
      ),
      params: {},
      context: {},
    });
    expect(missing.status).toBe(404);

    vi.spyOn(lookupModule, "lookupStation").mockResolvedValueOnce(SAMPLE_STATION);
    const ok = await oembedLoader({
      request: new Request(
        `https://elsewheremusic.com/api/oembed?url=${encodeURIComponent(`https://elsewheremusic.com/t/${UUID}`)}&maxwidth=400&maxheight=110`
      ),
      params: {},
      context: {},
    });
    expect(ok.status).toBe(200);
    expect(ok.headers.get("Access-Control-Allow-Origin")).toBe("*");
    const body = (await ok.json()) as unknown as { html: string; [key: string]: unknown };
    expect(body).toMatchObject({
      version: "1.0",
      type: "rich",
      provider_name: "Elsewhere",
      provider_url: "https://elsewheremusic.com",
      width: 400,
      height: 110,
      thumbnail_url: `https://elsewheremusic.com/ticket/${UUID}.png`,
    });
    expect(body.html).toContain(`https://elsewheremusic.com/embed/${UUID}`);
  });

  it("formats calm embed status lines without inventing songs", () => {
    expect(embedStatusText("idle", "Paris, France")).toBe("Paris, France");
    expect(embedStatusText("connecting", "Paris, France")).toBe("Paris, France · Connecting…");
    expect(embedStatusText("live", "Paris, France")).toBe("Paris, France · Live");
    expect(embedStatusText("error", "Paris, France")).toBe("Stream unavailable right now");
    expect(buildOEmbedResponse({
      origin: "https://elsewheremusic.com",
      station: SAMPLE_STATION,
      width: DEFAULT_EMBED_WIDTH,
      height: DEFAULT_EMBED_HEIGHT,
    }).type).toBe("rich");
  });

  it("wires chromeless embed route, oEmbed discovery link, typed buttons, and token CSS", () => {
    const route = read("app/routes/embed.$uuid.tsx");
    expect(route).toContain("embed: true");
    expect(route).toContain("application/json+oembed");
    expect(route).toContain("export function ErrorBoundary()");

    const ticketRoute = read("app/routes/t.$uuid.tsx");
    expect(ticketRoute).toContain("application/json+oembed");

    const root = read("app/root.tsx");
    expect(root).toContain("embed?: boolean");

    const player = read("app/components/embed/EmbedPlayer.tsx");
    const buttons = player.match(/<button\b[^>]*/g) ?? [];
    expect(buttons.length).toBeGreaterThan(0);
    for (const button of buttons) expect(button).toContain('type="button"');
    expect(player).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);

    const css = read("app/styles/18-embed.css");
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(css).not.toMatch(/box-shadow/);
    expect(readAppCss()).toContain(".ew-embed-card");
  });
});
