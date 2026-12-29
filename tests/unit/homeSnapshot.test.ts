import { readFileSync } from "node:fs";
import { describe, expect, it, vi } from "vitest";
import { homeSnapshotFor, serveHomeSnapshot, SNAPSHOT_DEALS } from "~/server/cloudflare/homeSnapshot";

const NOW = Date.UTC(2026, 11, 29, 4, 10);
const pick = (path: string, init?: RequestInit, random = 0) =>
  homeSnapshotFor(new Request(`https://elsewheremusic.com${path}`, init), NOW, random)?.path ?? null;
const android = { headers: { "User-Agent": "ElsewhereAndroid/1.7.10" } };

describe("home snapshot", () => {
  it("answers the plain home with this hour's copy, tracking links included", () => {
    expect(pick("/")).toBe("/_snapshots/home-04-0.snap");
    expect(pick("/", undefined, 0.999)).toBe(`/_snapshots/home-04-${SNAPSHOT_DEALS - 1}.snap`);
    expect(pick("/?utm_source=x&fbclid=1")).toBe("/_snapshots/home-04-0.snap");
  });

  it("answers in-app navigation and installed Android builds with data", () => {
    expect(pick("/_root.data")).toBe("/_snapshots/root-0.snap");
    expect(pick("/_root.data?_routes=routes%2F_index")).toBe("/_snapshots/index-0.snap");
    expect(pick("/?_data=routes%2F_index", android)).toBe("/_snapshots/android-0.snap");
  });

  it("leaves everything else to the live page", () => {
    for (const path of ["/?atlas=1", "/?passport=1", "/?tune=abc", "/?room=x", "/?_data=root", "/atlas", "/_root.data?q=jazz"]) {
      expect(pick(path), path).toBeNull();
    }
    expect(pick("/?_data=routes%2F_index")).toBeNull();
    expect(pick("/", { method: "POST" })).toBeNull();
  });

  it("falls through when the file is missing", async () => {
    const request = new Request("https://elsewheremusic.com/");
    expect(await serveHomeSnapshot(request, { fetch: async () => new Response("", { status: 404 }) })).toBeNull();
    expect(await serveHomeSnapshot(request, { fetch: async () => { throw new Error("down"); } })).toBeNull();
  });

  it("serves the file as an uncached page, without the visitor's validators", async () => {
    const fetch = vi.fn(async (_request: Request) => new Response("<html>"));
    const response = await serveHomeSnapshot(
      new Request("https://elsewheremusic.com/", { headers: { "If-None-Match": "x" } }), { fetch });
    expect(response?.headers.get("Content-Type")).toContain("text/html");
    expect(response?.headers.get("Cache-Control")).toBe("private, no-store");
    expect(fetch.mock.calls[0]?.[0].headers.get("If-None-Match")).toBeNull();
  });

  it("keeps the build script on the same number of deals", () => {
    expect(readFileSync("scripts/snapshot-home.mjs", "utf8")).toContain(`const DEALS = ${SNAPSHOT_DEALS};`);
  });
});
