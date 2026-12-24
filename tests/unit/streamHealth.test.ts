import { describe, expect, it, vi } from "vitest";
import type { ActionFunctionArgs } from "@remix-run/node";
import * as streamHealth from "~/services/health/streamHealth.server";
import {
  HEALTH_KEY,
  HEALTH_TTL_SECONDS,
  readStreamHealthReport,
  runStreamHealthTriage,
  type StreamHealthReport,
} from "~/services/health/streamHealth.server";
import { action as triageAction, loader as triageLoader } from "~/routes/api.health-triage";
import type { Station } from "~/types/radio";

const ENV = {
  KV_REST_API_URL: "https://redis.example.com/",
  KV_REST_API_TOKEN: "test-token",
} as unknown as NodeJS.ProcessEnv;

function makeStation(id: number, overrides: Partial<Station> = {}): Station {
  const url = overrides.streamUrl ?? overrides.url ?? `https://stream-${id}.example.com/live`;
  return {
    uuid: `station-${id}`,
    name: `Station ${id}`,
    url,
    streamUrl: url,
    favicon: "",
    country: "India",
    state: null,
    language: "English",
    tags: null,
    bitrate: 128,
    codec: "MP3",
    ...overrides,
  };
}

describe("streamHealth.server", () => {
  it("batches probes in groups of 6, classifies counts, sorts flagged, and writes Redis pipeline", async () => {
    const stations: Station[] = [
      makeStation(1, { streamUrl: "http://legacy-1.example.com/stream" }), // mixed_content
      makeStation(2), // ok
      makeStation(3), // slow
      makeStation(4), // down
      makeStation(5), // ok
      makeStation(6), // unknown (not counted in ok/slow/down/mixedContent)
      makeStation(7), // down
      makeStation(8, { streamUrl: "HTTP://legacy-2.example.com/stream" }), // mixed_content
    ];

    const outcomes: Record<string, { probeStatus: Station["probeStatus"]; probeLatencyMs: number | null }> = {
      "station-1": { probeStatus: "ok", probeLatencyMs: 210 },
      "station-2": { probeStatus: "ok", probeLatencyMs: 140 },
      "station-3": { probeStatus: "slow", probeLatencyMs: 2150 },
      "station-4": { probeStatus: "down", probeLatencyMs: 2200 },
      "station-5": { probeStatus: "ok", probeLatencyMs: 190 },
      "station-6": { probeStatus: "unknown", probeLatencyMs: null },
      "station-7": { probeStatus: "down", probeLatencyMs: null },
      "station-8": { probeStatus: "ok", probeLatencyMs: 320 },
    };

    let active = 0;
    let maxActive = 0;
    const probeFn = vi.fn(async (station: Station) => {
      active += 1;
      maxActive = Math.max(maxActive, active);
      await new Promise((resolve) => setTimeout(resolve, 15));
      active -= 1;
      const outcome = outcomes[station.uuid] ?? { probeStatus: "ok", probeLatencyMs: 100 };
      return {
        ...station,
        ...outcome,
        probeCheckedAt: "2026-12-24T00:00:00.000Z",
      };
    });

    const fetchImpl = vi.fn(
      async () => new Response(JSON.stringify([{ result: "OK" }, { result: 1 }]), { status: 200 }),
    );

    const report = await runStreamHealthTriage({
      stations,
      probeFn,
      env: ENV,
      fetchImpl: fetchImpl as unknown as typeof fetch,
    });

    expect(probeFn).toHaveBeenCalledTimes(8);
    expect(maxActive).toBeLessThanOrEqual(6);
    expect(maxActive).toBe(6);

    expect(report.total).toBe(8);
    expect(report.ok).toBe(2);
    expect(report.slow).toBe(1);
    expect(report.down).toBe(2);
    expect(report.mixedContent).toBe(2);
    expect(Number.isNaN(Date.parse(report.checkedAt))).toBe(false);

    expect(report.flagged.map((f) => [f.uuid, f.status, f.reason])).toEqual([
      ["station-4", "down", "down"],
      ["station-7", "down", "down"],
      ["station-3", "slow", "slow"],
      ["station-1", "ok", "mixed_content"],
      ["station-8", "ok", "mixed_content"],
    ]);
    expect(report.flagged[0]).toEqual({
      uuid: "station-4",
      name: "Station 4",
      country: "India",
      url: "https://stream-4.example.com/live",
      status: "down",
      latencyMs: 2200,
      reason: "down",
    });
    expect(report.flagged[1]?.latencyMs).toBeNull();

    expect(fetchImpl).toHaveBeenCalledTimes(1);
    const [url, init] = fetchImpl.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toBe("https://redis.example.com/pipeline");
    expect(init.method).toBe("POST");
    const commands = JSON.parse(String(init.body)) as unknown[][];
    expect(commands[0]?.[0]).toBe("SET");
    expect(commands[0]?.[1]).toBe(HEALTH_KEY);
    expect(JSON.parse(String(commands[0]?.[2]))).toEqual(report);
    expect(commands[1]).toEqual(["EXPIRE", HEALTH_KEY, HEALTH_TTL_SECONDS]);
    expect(HEALTH_TTL_SECONDS).toBe(86400);
  });

  it("round-trips a valid report from Redis and returns null on missing or corrupt data", async () => {
    const sample: StreamHealthReport = {
      checkedAt: "2026-12-24T01:00:00.000Z",
      total: 2,
      ok: 1,
      slow: 0,
      down: 1,
      mixedContent: 0,
      flagged: [
        {
          uuid: "station-1",
          name: "Station 1",
          country: "Japan",
          url: "https://stream-1.example.com/live",
          status: "down",
          latencyMs: 2200,
          reason: "down",
        },
      ],
    };

    const okFetch = vi.fn(
      async () => new Response(JSON.stringify([{ result: JSON.stringify(sample) }]), { status: 200 }),
    );
    const read = await readStreamHealthReport({ env: ENV, fetchImpl: okFetch as unknown as typeof fetch });
    expect(read).toEqual(sample);
    const [, init] = okFetch.mock.calls[0] as unknown as [string, RequestInit];
    expect(JSON.parse(String(init.body))).toEqual([["GET", HEALTH_KEY]]);

    const missingFetch = vi.fn(
      async () => new Response(JSON.stringify([{ result: null }]), { status: 200 }),
    );
    expect(await readStreamHealthReport({ env: ENV, fetchImpl: missingFetch as unknown as typeof fetch })).toBeNull();

    const corruptFetch = vi.fn(
      async () => new Response(JSON.stringify([{ result: "{not-json" }]), { status: 200 }),
    );
    expect(await readStreamHealthReport({ env: ENV, fetchImpl: corruptFetch as unknown as typeof fetch })).toBeNull();

    const badShapeFetch = vi.fn(
      async () =>
        new Response(
          JSON.stringify([{ result: JSON.stringify({ checkedAt: "now", flagged: "nope" }) }]),
          { status: 200 },
        ),
    );
    expect(await readStreamHealthReport({ env: ENV, fetchImpl: badShapeFetch as unknown as typeof fetch })).toBeNull();

    const errorFetch = vi.fn(async () => new Response("err", { status: 500 }));
    expect(await readStreamHealthReport({ env: ENV, fetchImpl: errorFetch as unknown as typeof fetch })).toBeNull();

    expect(
      await readStreamHealthReport({ env: { VERCEL: "1" } as unknown as NodeJS.ProcessEnv }),
    ).toBeNull();
  });
});

describe("api.health-triage route", () => {
  it("returns 404 from loader", () => {
    const res = triageLoader();
    expect(res.status).toBe(404);
  });

  it("returns 404 from action unless context.cloudflare.cron === true", async () => {
    const spy = vi.spyOn(streamHealth, "runStreamHealthTriage");
    const makeArgs = (context: unknown): ActionFunctionArgs => ({
      request: new Request("https://elsewheremusic.com/api/health-triage", { method: "POST" }),
      params: {},
      context: context as ActionFunctionArgs["context"],
    });

    expect((await triageAction(makeArgs(undefined))).status).toBe(404);
    expect((await triageAction(makeArgs({}))).status).toBe(404);
    expect((await triageAction(makeArgs({ cloudflare: { cron: false } }))).status).toBe(404);
    expect(spy).not.toHaveBeenCalled();
    spy.mockRestore();
  });

  it("runs triage and returns 200 JSON when context.cloudflare.cron === true", async () => {
    const mockReport: StreamHealthReport = {
      checkedAt: "2026-12-24T01:05:00.000Z",
      total: 24,
      ok: 22,
      slow: 1,
      down: 1,
      mixedContent: 0,
      flagged: [],
    };
    const spy = vi.spyOn(streamHealth, "runStreamHealthTriage").mockResolvedValue(mockReport);

    const res = await triageAction({
      request: new Request("https://elsewheremusic.com/api/health-triage", { method: "POST" }),
      params: {},
      context: { cloudflare: { cron: true } } as unknown as ActionFunctionArgs["context"],
    });

    expect(spy).toHaveBeenCalledTimes(1);
    expect(spy).toHaveBeenCalledWith({ limit: 24 });
    expect(res.status).toBe(200);
    expect(res.headers.get("Cache-Control")).toBe("no-store");
    expect(await res.json()).toEqual({ ok: true, report: mockReport });

    spy.mockRestore();
  });
});
