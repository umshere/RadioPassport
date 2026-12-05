import type { Station } from "~/types/radio";

export const KEPT_FILE_NAME = "elsewhere-kept-stations.m3u";

function oneLine(text: string) {
  return text.replace(/[\r\n,]+/g, " ").replace(/\s+/g, " ").trim();
}

function streamOf(station: Pick<Station, "streamUrl" | "url">): string | null {
  const raw = (station.streamUrl || station.url || "").trim();
  try {
    const url = new URL(raw);
    return url.protocol === "https:" || url.protocol === "http:" ? url.toString() : null;
  } catch {
    return null;
  }
}

/**
 * The kept stations as an extended M3U file that VLC, foobar2000, car
 * stereos and most radio players open. Live streams, so each length is -1.
 * Only what the station gave us: name, place, stream address.
 */
export function keptStationsM3u(
  stations: Array<Pick<Station, "name" | "streamUrl" | "url" | "city" | "country">>,
): string {
  const lines = ["#EXTM3U"];
  for (const station of stations) {
    const stream = streamOf(station);
    if (!stream) continue;
    const place = [station.city, station.country].map((part) => oneLine(part ?? "")).filter(Boolean).join(", ");
    const name = oneLine(station.name || "Station");
    lines.push(`#EXTINF:-1,${place ? `${name} (${place})` : name}`);
    lines.push(stream);
  }
  return `${lines.join("\n")}\n`;
}

/** Hands the file to the browser as a download. Runs inside the tap. */
export function saveKeptStations(stations: Parameters<typeof keptStationsM3u>[0]) {
  if (typeof document === "undefined") return;
  const blob = new Blob([keptStationsM3u(stations)], { type: "audio/x-mpegurl" });
  const href = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = href;
  link.download = KEPT_FILE_NAME;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(href), 1000);
}
