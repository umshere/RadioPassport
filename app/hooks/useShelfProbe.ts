import { useEffect, useMemo, useState } from "react";
import type { Station } from "~/types/radio";
import { applyLiveCatalog } from "~/utils/stationMeta";

type ProbePatch = Pick<Station, "uuid" | "probeStatus" | "probeLatencyMs" | "probeCheckedAt">;

const SHELF_SIZE = 8;

export function useShelfProbe(stations: Station[], key = "default") {
  const [result, setResult] = useState<{
    key: string;
    body: string;
    patches: Record<string, ProbePatch>;
  } | null>(null);
  const leading = stations.slice(0, SHELF_SIZE);
  // This request changes only when a leading target changes, even when the
  // catalog is recreated with equivalent station objects.
  const body = leading.length
    ? JSON.stringify({ stations: leading.map(({ uuid, url, streamUrl }) => ({ uuid, url, streamUrl })) })
    : null;

  useEffect(() => {
    if (!body) return;
    const controller = new AbortController();
    void fetch("/api/stations/probe", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body,
      signal: controller.signal,
    })
      .then(async (response) => {
        if (!response.ok) return;
        const payload = (await response.json()) as { stations?: ProbePatch[] };
        if (!controller.signal.aborted) {
          setResult({ key, body, patches: Object.fromEntries((payload.stations ?? []).map((patch) => [patch.uuid, patch])) });
        }
      })
      .catch(() => undefined);
    return () => controller.abort();
  }, [body, key]);

  return useMemo(() => {
    const patches = result?.key === key && result.body === body ? result.patches : null;
    const merged = patches ? stations.map((station) => {
      const patch = patches[station.uuid];
      return patch ? { ...station, ...patch } : station;
    }) : stations;
    return applyLiveCatalog(merged);
  }, [body, key, result, stations]);
}
