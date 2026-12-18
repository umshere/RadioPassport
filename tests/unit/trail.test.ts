import { describe, expect, it, vi } from "vitest";
import { readTrail, readTrailSummary, recordTrail, TRAIL_TTL_SECONDS } from "~/services/keeper/trail.server";

const ENV = {
  KV_REST_API_URL: "https://redis.example.com/",
  KV_REST_API_TOKEN: "test-token",
} as unknown as NodeJS.ProcessEnv;

const UUID_A = "11111111-1111-4111-8111-111111111111";
const UUID_B = "22222222-2222-4222-8222-222222222222";
const CURATED = "ew-curated-kexp-seattle";

describe("anonymous listener trails", () => {
  it("records a valid transition via Redis pipeline with ZINCRBY and 90-day EXPIRE", async () => {
    const fetchImpl = vi.fn(async () => new Response(JSON.stringify([{ result: 1 }, { result: 1 }]), { status: 200 }));
    const ok = await recordTrail(UUID_A, CURATED, { env: ENV, fetchImpl: fetchImpl as unknown as typeof fetch });
    expect(ok).toBe(true);
    expect(fetchImpl).toHaveBeenCalledTimes(1);
    const [url, init] = fetchImpl.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toBe("https://redis.example.com/pipeline");
    expect(JSON.parse(String(init.body))).toEqual([
      ["ZINCRBY", `ew:trail:${UUID_A}`, 1, CURATED],
      ["EXPIRE", `ew:trail:${UUID_A}`, TRAIL_TTL_SECONDS],
    ]);
  });

  it("rejects same-station transitions and invalid IDs without calling Redis", async () => {
    const fetchImpl = vi.fn();
    expect(await recordTrail(UUID_A, UUID_A, { env: ENV, fetchImpl: fetchImpl as unknown as typeof fetch })).toBe(false);
    expect(await recordTrail("not-a-uuid", UUID_B, { env: ENV, fetchImpl: fetchImpl as unknown as typeof fetch })).toBe(false);
    expect(await recordTrail(UUID_A, "bad", { env: ENV, fetchImpl: fetchImpl as unknown as typeof fetch })).toBe(false);
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  it("reads top next stations via ZREVRANGE and filters invalid or self entries", async () => {
    const fetchImpl = vi.fn(async () =>
      new Response(JSON.stringify([{ result: [UUID_B, "garbage", UUID_A, CURATED] }]), { status: 200 }),
    );
    const stations = await readTrail(UUID_A, 5, { env: ENV, fetchImpl: fetchImpl as unknown as typeof fetch });
    expect(stations).toEqual([UUID_B, CURATED]);
    const [, init] = fetchImpl.mock.calls[0] as unknown as [string, RequestInit];
    expect(JSON.parse(String(init.body))).toEqual([["ZREVRANGE", `ew:trail:${UUID_A}`, 0, 4]]);
  });

  it("returns quietly when Redis is unconfigured or fails", async () => {
    expect(await recordTrail(UUID_A, UUID_B, { env: {} as NodeJS.ProcessEnv })).toBe(false);
    expect(await readTrail(UUID_A, 5, { env: {} as NodeJS.ProcessEnv })).toEqual([]);
    const failing = vi.fn(async () => new Response("err", { status: 500 }));
    expect(await readTrail(UUID_A, 5, { env: ENV, fetchImpl: failing as unknown as typeof fetch })).toEqual([]);
  });

  it("summarizes active trail edges with curated station names", async () => {
    const fetchImpl = vi.fn(async (_url: string, init?: RequestInit) => {
      const cmds = JSON.parse(String(init?.body)) as string[][];
      if (cmds[0]?.[0] === "SCAN") {
        return new Response(JSON.stringify([{ result: ["0", [`ew:trail:${CURATED}`]] }]), { status: 200 });
      }
      return new Response(JSON.stringify([{ result: [CURATED, "4"] }]), { status: 200 });
    });
    const summary = await readTrailSummary(5, { env: ENV, fetchImpl: fetchImpl as unknown as typeof fetch });
    expect(summary.activeSources).toBe(1);
    expect(summary.topEdges).toEqual([]);
  });
});
