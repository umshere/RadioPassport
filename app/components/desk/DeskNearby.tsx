import { FlipBoard } from "~/components/radio-passport/FlipBoard";
import { stationLocation } from "~/components/radio-passport/StationRow";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { formatClock, localDateAtLongitude, solarHourFromLocal } from "~/utils/localTime";
import { distanceKm, formatDistanceLabel } from "~/utils/stationRanking";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";

function initial(name: string): string {
  return (tidyStationName(name).match(/[\p{L}\p{N}]/u)?.[0] ?? "·").toUpperCase();
}

function hasCoords(station: Station): boolean {
  return (
    typeof station.latitude === "number" &&
    Number.isFinite(station.latitude) &&
    typeof station.longitude === "number" &&
    Number.isFinite(station.longitude)
  );
}

/**
 * Compact horizontal shelf of working nearby stations for the active station
 * on the Desk, reusing `.ew-shelf` cards with square corners and Haversine distance.
 */
export function DeskNearby({
  currentStation,
  stations,
  now,
}: {
  currentStation: Station;
  stations: Station[];
  now: Date;
}) {
  const startStation = usePlayerStore((state) => state.startStation);
  if (!stations.length) return null;

  return (
    <section className="ew-shelf" aria-labelledby="ew-nearby-title">
      <header className="ew-shelf-head">
        <h2 id="ew-nearby-title" className="ew-shelf-title">
          Nearby stations
        </h2>
      </header>
      <ol className="ew-shelf-strip">
        {stations.map((station) => {
          const where = stationLocation(station);
          const name = tidyStationName(station.name);
          const local = hasCoords(station)
            ? localDateAtLongitude(station.longitude!, now)
            : null;
          const clock = local ? formatClock(local) : "--:--";
          const hour = local ? solarHourFromLocal(local).toLowerCase() : "unknown";
          const distance =
            hasCoords(currentStation) && hasCoords(station)
              ? formatDistanceLabel(
                  distanceKm(
                    currentStation.latitude!,
                    currentStation.longitude!,
                    station.latitude!,
                    station.longitude!
                  )
                )
              : null;

          return (
            <li key={station.uuid}>
              <button
                type="button"
                className="ew-shelf-card"
                data-hour={hour}
                onClick={() => startStation(station, { preserveQueue: true, autoPlay: true })}
                aria-label={`${where}, ${name}${distance ? `, ${distance}` : ""}`}
              >
                <span className="ew-shelf-art" aria-hidden="true">
                  {initial(station.name)}
                </span>
                <span className="ew-shelf-copy">
                  <b>{name}</b>
                  <small>
                    <span className="ew-shelf-clock" aria-hidden="true">
                      <FlipBoard text={clock} className="is-board" />
                    </span>
                    {where}
                  </small>
                  {distance ? <small className="ew-shelf-why">{distance}</small> : null}
                </span>
              </button>
            </li>
          );
        })}
      </ol>
    </section>
  );
}
