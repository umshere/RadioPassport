import vocabulary from "~/data/vocabulary.json";
import type { Station } from "~/types/radio";
import { tagGenre } from "~/components/genre/genrePage";
import { formatClock, solarHourFromLocal, stationLocalDate } from "~/utils/localTime";

export type FindInput = { sound: string; place: string | null; hour: string | null; limit: number };
export type FindError = { error: string };

function normalize(value: string) {
  return value.trim().toLocaleLowerCase().replace(/[’'`]/g, "").replace(/[-_/]+/g, " ").replace(/\s+/g, " ");
}

export function parseFindInput(params: URLSearchParams): FindInput | FindError {
  const rawSound = params.get("sound")?.trim() ?? "";
  if (!rawSound || rawSound.length > 80) return { error: "sound is required and must be 1 to 80 characters" };
  const soundKey = normalize(rawSound);
  const sound = vocabulary.sounds.find((entry) => [entry.slug, entry.name, ...entry.aliases].some((value) => normalize(value) === soundKey));
  if (!sound) return { error: "sound was not recognized" };
  const placeRaw = params.get("place")?.trim() ?? "";
  if (placeRaw.length > 100) return { error: "place must be 100 characters or fewer" };
  const hourRaw = params.get("hour")?.trim() ?? "";
  if (hourRaw.length > 40) return { error: "hour must be 40 characters or fewer" };
  let hour: string | null = null;
  if (hourRaw) {
    const key = normalize(hourRaw);
    const match = vocabulary.hours.find((entry) => [entry.bucket, entry.phrase, ...entry.aliases].some((value) => normalize(value) === key));
    if (!match) return { error: "hour was not recognized" };
    hour = match.bucket;
  }
  const limitRaw = params.get("limit");
  let limit = 10;
  if (limitRaw !== null) {
    if (!/^\d{1,3}$/.test(limitRaw)) return { error: "limit must be a whole number" };
    limit = Math.max(1, Math.min(10, Number(limitRaw)));
  }
  return { sound: sound.slug, place: placeRaw || null, hour, limit };
}

export function findStations(stations: readonly Station[], input: FindInput, now = new Date()) {
  const sound = vocabulary.sounds.find((entry) => entry.slug === input.sound)!;
  const place = input.place?.toLocaleLowerCase();
  return stations.filter((station) => station.lastCheckOk === true)
    .filter((station) => {
      const tags = station.tagList?.length ? station.tagList : station.tags?.split(",") ?? [];
      return tags.some((tag) => tagGenre(tag)?.family === sound.family)
        || (!tags.length && tagGenre(station.name)?.family === sound.family);
    })
    .filter((station) => !place || `${station.city ?? ""} ${station.country ?? ""}`.toLocaleLowerCase().includes(place))
    .map((station) => {
      const localDate = stationLocalDate(station, now);
      return {
        name: station.name,
        city: station.city ?? null,
        country: station.country || null,
        sound: sound.name,
        localTime: localDate ? formatClock(localDate) : null,
        url: `https://elsewheremusic.com/t/${encodeURIComponent(station.uuid)}`,
        hour: localDate ? solarHourFromLocal(localDate) : null,
      };
    })
    .filter((station) => !input.hour || station.hour === input.hour)
    .slice(0, input.limit)
    .map(({ hour: _hour, ...station }) => station);
}

