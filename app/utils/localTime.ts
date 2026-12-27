import { countryLocalDate } from "./countryClock";
import vocabulary from "~/data/vocabulary.json";

export type SolarHour = "Dawn" | "Midday" | "Dusk" | "Night";

export function offsetHoursFromLongitude(longitude: number) {
  const clamped = Math.max(-180, Math.min(180, longitude));
  return Math.round(clamped / 15);
}

export function localDateAtLongitude(longitude: number, now = new Date()) {
  return new Date(
    now.getTime() + offsetHoursFromLongitude(longitude) * 3_600_000
  );
}

function hourBucket(hour: number): SolarHour {
  return vocabulary.hours.find(({ start, end }) => start < end
    ? hour >= start && hour < end
    : hour >= start || hour < end)?.bucket as SolarHour ?? "Night";
}

export function solarHourFromDate(date: Date): SolarHour {
  return hourBucket(date.getHours());
}

export function solarHourAtLongitude(longitude: number, now = new Date()) {
  return hourBucket(localDateAtLongitude(longitude, now).getUTCHours());
}

/** The hour word for a local Date (UTC fields read the local time). */
export function solarHourFromLocal(local: Date): SolarHour {
  return hourBucket(local.getUTCHours());
}

/**
 * The wall clock at a station, as a Date whose UTC fields read the local time.
 * With a real station longitude, use the official time in single-zone
 * countries (India, Germany, Japan…) or the local solar time elsewhere.
 */
export function stationLocalDate(
  station: { longitude?: number | null; countryCode?: string | null },
  now = new Date(),
): Date | null {
  const { longitude } = station;
  if (typeof longitude !== "number" || !Number.isFinite(longitude) || Math.abs(longitude) > 180) {
    return null;
  }
  return countryLocalDate(station.countryCode, now) ?? localDateAtLongitude(longitude, now);
}

export function formatClock(date: Date) {
  return `${String(date.getUTCHours()).padStart(2, "0")}:${String(
    date.getUTCMinutes()
  ).padStart(2, "0")}`;
}

export function formatLocalLabel(place: string, date: Date) {
  return `${formatClock(date)} in ${place}`;
}

export function stationMatchesSolarHour(
  longitude: number | null | undefined,
  hour: SolarHour | null,
  now = new Date()
) {
  if (!hour) return true;
  if (typeof longitude !== "number") return false;
  return solarHourAtLongitude(longitude, now) === hour;
}
