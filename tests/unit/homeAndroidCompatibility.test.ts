import { describe, expect, it, vi } from "vitest";
import type { LoaderFunctionArgs } from "@remix-run/node";

const { loadAtlasCountries } = vi.hoisted(() => ({
  loadAtlasCountries: vi.fn(async () => [{ name: "India", iso_3166_1: "IN", stationcount: 10 }]),
}));

vi.mock("~/services/home/homeBoard.server", () => ({
  HOME_NO_STORE: { "Cache-Control": "private, no-store" },
  loadHomeBoard: async () => ({ stations: [] }),
  loadAtlasCountries,
}));
vi.mock("~/services/genre/curatedSounds.server", () => ({ loadCuratedStations: async () => [] }));
vi.mock("~/services/home/homeShelves.server", () => ({ homeShelfData: () => ({ shelves: [], labels: {} }) }));
vi.mock("~/services/genre/genrePage.server", () => ({ homeGenreTiles: () => [] }));
vi.mock("~/pages/HomeRedesign", () => ({ HomeRedesign: () => null }));

import { loader } from "~/routes/_index";

function home(userAgent: string) {
  const request = new Request("https://elsewheremusic.com/?_data=routes%2F_index", {
    headers: { "User-Agent": userAgent },
  });
  return loader({ request } as LoaderFunctionArgs);
}

describe("Home country data compatibility", () => {
  it("fetches the Atlas directory only for installed Android clients", async () => {
    expect(await (await home("Mozilla/5.0")).json()).not.toHaveProperty("countries");
    expect(loadAtlasCountries).not.toHaveBeenCalled();
    expect(await (await home("ElsewhereAndroid/1.0")).json()).toMatchObject({
      countries: [{ iso_3166_1: "IN" }],
    });
    expect(loadAtlasCountries).toHaveBeenCalledOnce();
  });
});
