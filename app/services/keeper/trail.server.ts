import { isStationUuid } from "~/services/station/lookup.server";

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
