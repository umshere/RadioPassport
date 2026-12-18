import { isStationUuid, lookupStation } from "~/services/station/lookup.server";

/**
 * Anonymous collective listener trails: station A → station B transitions
 * recorded when a listener lingers on A and tunes to B. Zero IP, zero user ID,
 * zero text — just sorted-set counts in Upstash Redis with a 90-day TTL.
 * Never on the audio path; fails silently when Redis is unconfigured or slow.
 */
export const TRAIL_TTL_SECONDS = 60 * 60 * 24 * 90;
export const TRAIL_MAX_LIMIT = 10;
const WRITE_TIMEOUT_MS = 2500;
const READ_TIMEOUT_MS = 2000;

export type TrailDeps = {
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
};

function redisConfig(env: NodeJS.ProcessEnv = process.env) {
  const url = env.KV_REST_API_URL || env.UPSTASH_REDIS_REST_URL;
  const token = env.KV_REST_API_TOKEN || env.UPSTASH_REDIS_REST_TOKEN;
  return url && token ? { url: url.replace(/\/$/, ""), token } : null;
}

async function pipeline(
  commands: unknown[][],
  timeoutMs: number,
  deps: TrailDeps = {},
): Promise<Array<{ result?: unknown }> | null> {
  const cfg = redisConfig(deps.env);
  if (!cfg) return null;
  const fetchImpl = deps.fetchImpl ?? fetch;
  try {
    // Promise.race instead of AbortController.abort() (Remix server convention).
    const response = await Promise.race([
      fetchImpl(`${cfg.url}/pipeline`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${cfg.token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(commands),
      }),
      new Promise<never>((_, reject) =>
        setTimeout(() => reject(new Error("trail_timeout")), timeoutMs),
      ),
    ]);
    if (!response.ok) return null;
    return (await response.json()) as Array<{ result?: unknown }>;
  } catch {
    return null;
  }
}

/** Record one anonymous transition from `fromId` to `toId`. */
export async function recordTrail(
  fromId: unknown,
  toId: unknown,
  deps: TrailDeps = {},
): Promise<boolean> {
  if (!isStationUuid(fromId) || !isStationUuid(toId) || fromId === toId) return false;
  const key = `ew:trail:${fromId}`;
  const res = await pipeline(
    [
      ["ZINCRBY", key, 1, toId],
      ["EXPIRE", key, TRAIL_TTL_SECONDS],
    ],
    WRITE_TIMEOUT_MS,
    deps,
  );
  return res !== null;
}

/** Read the top next station UUIDs listeners tuned to after `fromId`. */
export async function readTrail(
  fromId: unknown,
  limit = 5,
  deps: TrailDeps = {},
): Promise<string[]> {
  if (!isStationUuid(fromId)) return [];
  const safeLimit = Math.max(1, Math.min(TRAIL_MAX_LIMIT, Math.floor(limit || 5)));
  const res = await pipeline(
    [["ZREVRANGE", `ew:trail:${fromId}`, 0, safeLimit - 1]],
    READ_TIMEOUT_MS,
    deps,
  );
  const raw = res?.[0]?.result;
  if (!Array.isArray(raw)) return [];
  return raw.filter((id): id is string => isStationUuid(id) && id !== fromId);
}

export type TrailEdge = {
  fromId: string;
  toId: string;
  fromName: string;
  toName: string;
  count: number;
};

export type TrailSummary = {
  activeSources: number;
  topEdges: TrailEdge[];
};

/** Read top community listener trails (A → B) for /admin without blocking on slow lookups. */
export async function readTrailSummary(
  limit = 8,
  deps: TrailDeps = {},
): Promise<TrailSummary> {
  const scan = await pipeline([["SCAN", "0", "MATCH", "ew:trail:*", "COUNT", 60]], READ_TIMEOUT_MS, deps);
  const scanResult = scan?.[0]?.result;
  const keys = Array.isArray(scanResult) && Array.isArray(scanResult[1])
    ? (scanResult[1] as unknown[]).filter((k): k is string => typeof k === "string" && k.startsWith("ew:trail:")).slice(0, 20)
    : [];
  if (!keys.length) return { activeSources: 0, topEdges: [] };

  const zres = await pipeline(
    keys.map((key) => ["ZREVRANGE", key, 0, 2, "WITHSCORES"]),
    READ_TIMEOUT_MS,
    deps,
  );
  if (!zres) return { activeSources: keys.length, topEdges: [] };

  const rawEdges: Array<{ fromId: string; toId: string; count: number }> = [];
  for (let i = 0; i < keys.length; i += 1) {
    const fromId = keys[i]!.slice("ew:trail:".length);
    const flat = zres[i]?.result;
    if (!isStationUuid(fromId) || !Array.isArray(flat)) continue;
    for (let j = 0; j + 1 < flat.length; j += 2) {
      const toId = flat[j];
      const score = Number(flat[j + 1]);
      if (isStationUuid(toId) && toId !== fromId && Number.isFinite(score) && score > 0) {
        rawEdges.push({ fromId, toId, count: Math.round(score) });
      }
    }
  }

  rawEdges.sort((a, b) => b.count - a.count);
  const top = rawEdges.slice(0, limit);
  if (!top.length) return { activeSources: keys.length, topEdges: [] };

  const ids = [...new Set(top.flatMap((e) => [e.fromId, e.toId]))];
  const names = new Map<string, string>();
  await Promise.race([
    Promise.all(
      ids.map(async (id) => {
        try {
          const station = await lookupStation(id);
          if (station?.name) names.set(id, station.name);
        } catch {
          // Keep UUID fallback.
        }
      }),
    ),
    new Promise<void>((resolve) => setTimeout(resolve, 1500)),
  ]);

  return {
    activeSources: keys.length,
    topEdges: top.map((e) => ({
      ...e,
      fromName: names.get(e.fromId) ?? e.fromId.slice(0, 8),
      toName: names.get(e.toId) ?? e.toId.slice(0, 8),
    })),
  };
}
