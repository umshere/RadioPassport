import { promises as fs } from "node:fs";
import path from "node:path";
import curated from "~/data/curatedStations.json";
import { probeStationStream } from "~/server/stations/probe";
import { loadHomeBoard } from "~/services/home/homeBoard.server";
import type { Station } from "~/types/radio";

export type HealthFlagReason = "down" | "slow" | "mixed_content";

export type FlaggedStation = {
  uuid: string;
  name: string;
  country: string;
  url: string;
  status: "down" | "slow" | "ok";
  latencyMs: number | null;
  reason: HealthFlagReason;
};

export type StreamHealthReport = {
  checkedAt: string;
  total: number;
  ok: number;
  slow: number;
  down: number;
  mixedContent: number;
  flagged: FlaggedStation[];
};

export const HEALTH_KEY = "ew:health:latest";
export const HEALTH_TTL_SECONDS = 60 * 60 * 24;
const BATCH_SIZE = 6;
const DEFAULT_LIMIT = 24;
const MAX_LIMIT = 48;
const REDIS_TIMEOUT_MS = 2500;

const REASON_ORDER: Record<HealthFlagReason, number> = {
  down: 0,
  slow: 1,
  mixed_content: 2,
};

type RedisDeps = {
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
};

export type StreamHealthTriageOptions = RedisDeps & {
  limit?: number;
  stations?: Station[];
  probeFn?: typeof probeStationStream;
};

function redisConfig(env: NodeJS.ProcessEnv = process.env) {
  const url = env.KV_REST_API_URL || env.UPSTASH_REDIS_REST_URL;
  const token = env.KV_REST_API_TOKEN || env.UPSTASH_REDIS_REST_TOKEN;
  return url && token ? { url: url.replace(/\/$/, ""), token } : null;
}

function localHealthFile(): string | null {
  try {
    if (typeof process === "undefined" || typeof process.cwd !== "function") return null;
    return path.join(process.cwd(), ".data", "health.json");
  } catch {
    return null;
  }
}

async function pipeline(
  commands: unknown[][],
  timeoutMs: number,
  deps: RedisDeps = {},
): Promise<Array<{ result?: unknown }> | null> {
  const cfg = redisConfig(deps.env);
  if (!cfg) return null;
  const fetchImpl = deps.fetchImpl ?? fetch;
  let timer: ReturnType<typeof setTimeout> | undefined;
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
      new Promise<never>((_, reject) => {
        timer = setTimeout(() => reject(new Error("health_timeout")), timeoutMs);
      }),
    ]);
    if (!response.ok) return null;
    return (await response.json()) as Array<{ result?: unknown }>;
  } catch {
    return null;
  } finally {
    if (timer !== undefined) clearTimeout(timer);
  }
}

function clampLimit(limit?: number): number {
  const value = typeof limit === "number" && Number.isFinite(limit) ? Math.floor(limit) : DEFAULT_LIMIT;
  return Math.max(1, Math.min(MAX_LIMIT, value));
}

function dedupeStations(stations: Station[], limit: number): Station[] {
  const seen = new Set<string>();
  const out: Station[] = [];
  for (const station of stations) {
    if (!station?.uuid || seen.has(station.uuid)) continue;
    seen.add(station.uuid);
    out.push(station);
    if (out.length >= limit) break;
  }
  return out;
}

async function gatherStations(limit: number): Promise<Station[]> {
  const curatedStations = (curated as Array<Partial<Station> & { uuid: string }>).map(
    (entry) => ({ favicon: "", ...entry }) as Station,
  );
  const picked = dedupeStations(curatedStations, limit);
  if (picked.length >= limit) return picked;

  try {
    const board = await loadHomeBoard();
    const combined = [...picked, ...board.stations];
    return dedupeStations(combined, limit);
  } catch {
    return picked;
  }
}

function isValidStatus(value: unknown): value is FlaggedStation["status"] {
  return value === "down" || value === "slow" || value === "ok";
}

function isValidReason(value: unknown): value is HealthFlagReason {
  return value === "down" || value === "slow" || value === "mixed_content";
}

function isNonNegativeFinite(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value) && value >= 0;
}

function parseFlaggedStation(value: unknown): FlaggedStation | null {
  if (!value || typeof value !== "object") return null;
  const item = value as Record<string, unknown>;
  if (
    typeof item.uuid !== "string" ||
    typeof item.name !== "string" ||
    typeof item.country !== "string" ||
    typeof item.url !== "string" ||
    !isValidStatus(item.status) ||
    !isValidReason(item.reason)
  ) {
    return null;
  }
  const latencyMs = item.latencyMs;
  if (latencyMs !== null && !(typeof latencyMs === "number" && Number.isFinite(latencyMs))) {
    return null;
  }
  return {
    uuid: item.uuid,
    name: item.name,
    country: item.country,
    url: item.url,
    status: item.status,
    latencyMs,
    reason: item.reason,
  };
}

function parseStreamHealthReport(raw: unknown): StreamHealthReport | null {
  let parsed: unknown = raw;
  if (typeof raw === "string") {
    try {
      parsed = JSON.parse(raw);
    } catch {
      return null;
    }
  }
  if (!parsed || typeof parsed !== "object") return null;
  const record = parsed as Record<string, unknown>;
  if (
    typeof record.checkedAt !== "string" ||
    record.checkedAt.length === 0 ||
    !isNonNegativeFinite(record.total) ||
    !isNonNegativeFinite(record.ok) ||
    !isNonNegativeFinite(record.slow) ||
    !isNonNegativeFinite(record.down) ||
    !isNonNegativeFinite(record.mixedContent) ||
    !Array.isArray(record.flagged)
  ) {
    return null;
  }
  const flagged: FlaggedStation[] = [];
  for (const entry of record.flagged) {
    const valid = parseFlaggedStation(entry);
    if (!valid) return null;
    flagged.push(valid);
  }
  return {
    checkedAt: record.checkedAt,
    total: record.total,
    ok: record.ok,
    slow: record.slow,
    down: record.down,
    mixedContent: record.mixedContent,
    flagged,
  };
}

async function writeLocalReport(report: StreamHealthReport): Promise<void> {
  const file = localHealthFile();
  if (!file || typeof fs?.mkdir !== "function" || typeof fs?.writeFile !== "function") return;
  try {
    await fs.mkdir(path.dirname(file), { recursive: true });
    await fs.writeFile(file, JSON.stringify(report));
  } catch {
    // Cloudflare Workers or read-only runtimes without Redis should not crash.
  }
}

async function readLocalReport(): Promise<StreamHealthReport | null> {
  const file = localHealthFile();
  if (!file || typeof fs?.readFile !== "function") return null;
  try {
    const text = await fs.readFile(file, "utf8");
    return parseStreamHealthReport(text);
  } catch {
    return null;
  }
}

/**
 * Probe a bounded sample of stations in batches of 6 and store the summary in
 * Upstash Redis (or `.data/health.json` in local dev only).
 *
 * Counts: `ok` = healthy HTTPS, `slow` = slow, `down` = down,
 * `mixedContent` = reachable HTTP-only (`ok + slow + down + mixedContent <= total`).
 */
export async function runStreamHealthTriage(
  options: StreamHealthTriageOptions = {},
): Promise<StreamHealthReport> {
  const limit = clampLimit(options.limit);
  const env = options.env ?? process.env;
  const probeFn = options.probeFn ?? probeStationStream;
  const targets = options.stations
    ? dedupeStations(options.stations, limit)
    : await gatherStations(limit);

  const probedStations: Station[] = [];
  for (let i = 0; i < targets.length; i += BATCH_SIZE) {
    const batch = targets.slice(i, i + BATCH_SIZE);
    const results = await Promise.all(batch.map((station) => probeFn(station)));
    probedStations.push(...results);
  }

  let ok = 0;
  let slow = 0;
  let down = 0;
  let mixedContent = 0;
  const flagged: FlaggedStation[] = [];

  for (const station of probedStations) {
    const url = (station.streamUrl ?? station.url ?? "").trim();
    const latencyMs =
      typeof station.probeLatencyMs === "number" && Number.isFinite(station.probeLatencyMs)
        ? station.probeLatencyMs
        : null;

    if (station.probeStatus === "down") {
      down += 1;
      flagged.push({
        uuid: station.uuid,
        name: station.name,
        country: station.country,
        url,
        status: "down",
        latencyMs,
        reason: "down",
      });
    } else if (station.probeStatus === "slow") {
      slow += 1;
      flagged.push({
        uuid: station.uuid,
        name: station.name,
        country: station.country,
        url,
        status: "slow",
        latencyMs,
        reason: "slow",
      });
    } else if (station.probeStatus === "ok") {
      if (/^http:\/\//i.test(url)) {
        mixedContent += 1;
        flagged.push({
          uuid: station.uuid,
          name: station.name,
          country: station.country,
          url,
          status: "ok",
          latencyMs,
          reason: "mixed_content",
        });
      } else {
        ok += 1;
      }
    }
  }

  flagged.sort((a, b) => REASON_ORDER[a.reason] - REASON_ORDER[b.reason]);

  const report: StreamHealthReport = {
    checkedAt: new Date().toISOString(),
    total: probedStations.length,
    ok,
    slow,
    down,
    mixedContent,
    flagged,
  };

  if (redisConfig(env)) {
    await pipeline(
      [
        ["SET", HEALTH_KEY, JSON.stringify(report)],
        ["EXPIRE", HEALTH_KEY, HEALTH_TTL_SECONDS],
      ],
      REDIS_TIMEOUT_MS,
      { env, fetchImpl: options.fetchImpl },
    );
  } else if (!env.VERCEL) {
    await writeLocalReport(report);
  }

  return report;
}

/** Read the latest stream health triage report from Redis (or local dev file). */
export async function readStreamHealthReport(
  deps: RedisDeps = {},
): Promise<StreamHealthReport | null> {
  const env = deps.env ?? process.env;
  if (redisConfig(env)) {
    const res = await pipeline([["GET", HEALTH_KEY]], REDIS_TIMEOUT_MS, {
      env,
      fetchImpl: deps.fetchImpl,
    });
    const raw = res?.[0]?.result;
    if (typeof raw !== "string") return null;
    return parseStreamHealthReport(raw);
  }
  if (!env.VERCEL) {
    return readLocalReport();
  }
  return null;
}
