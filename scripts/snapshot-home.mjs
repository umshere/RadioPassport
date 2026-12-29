#!/usr/bin/env node
// snapshot-home.mjs — render the home from the Workers build into build/client/_snapshots.
// Runs at the end of `npm run build:cf`. server/cloudflare/homeSnapshot.ts serves the files.
import { execFileSync } from "node:child_process";
import { mkdirSync, rmSync, writeFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import remixCloudflare from "@remix-run/cloudflare";

// Keep in step with SNAPSHOT_DEALS in server/cloudflare/homeSnapshot.ts (unit-tested).
const DEALS = 3;
const HOUR_MS = 3_600_000;
const MIN_STATIONS = 100;
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const out = path.join(root, "build/client/_snapshots");

// The root loader only publishes this public flag; it is on in production.
globalThis.__CF_ENV__ = { NODE_ENV: "production", KEEPER_ASK_ENABLED: process.env.KEEPER_ASK_ENABLED ?? "1" };

const build = await import(path.join(root, "build/server/index.js"));
const handle = remixCloudflare.createRequestHandler(build, "production");

const RealDate = Date;
let at = RealDate.now();
globalThis.Date = class extends RealDate {
  constructor(...args) {
    if (args.length) super(...args);
    else super(at);
  }
  static now() {
    return at;
  }
};

async function get(url, headers = {}) {
  const response = await handle(new Request(`https://elsewheremusic.com${url}`, { headers }), {});
  const body = await response.text();
  if (response.status !== 200) throw new Error(`${url} answered ${response.status}`);
  return body;
}

const ANDROID = { "User-Agent": "ElsewhereAndroid/snapshot" };
const start = at;

/** A directory outage must not be saved as an empty home. */
async function assertFullHome() {
  for (let attempt = 1; ; attempt += 1) {
    const data = JSON.parse(await get("/?_data=routes%2F_index", ANDROID));
    const stations = data.stations?.length ?? 0;
    const countries = data.countries?.length ?? 0;
    if (stations >= MIN_STATIONS && countries >= MIN_STATIONS) return stations;
    if (attempt === 3) throw new Error(`Home has ${stations} stations and ${countries} countries; not saving it.`);
    await new Promise((resolve) => setTimeout(resolve, 3000));
  }
}

rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });
const save = (name, body) => writeFileSync(path.join(out, `${name}.snap`), body);

const stations = await assertFullHome();
for (let deal = 0; deal < DEALS; deal += 1) {
  at = start - deal * 1000;
  save(`root-${deal}`, await get("/_root.data"));
  save(`index-${deal}`, await get("/_root.data?_routes=routes%2F_index"));
  save(`android-${deal}`, await get("/?_data=routes%2F_index", ANDROID));
}
// Backwards in time, so the build's station cache never expires between copies.
const thisHour = Math.floor(start / HOUR_MS) * HOUR_MS;
for (let back = 1; back <= 24; back += 1) {
  for (let deal = 0; deal < DEALS; deal += 1) {
    at = thisHour - back * HOUR_MS + HOUR_MS / 2 + deal * 1000;
    const html = await get("/");
    if (!html.includes("ew-sky-ground") || !html.includes("streamController.close()")) throw new Error("The home rendered incomplete.");
    save(`home-${String(new RealDate(at).getUTCHours()).padStart(2, "0")}-${deal}`, html);
  }
}
// scripts/refresh-home.sh re-ships only the commit that is already live.
writeFileSync(path.join(out, "commit.txt"), execFileSync("git", ["rev-parse", "HEAD"], { cwd: root, encoding: "utf8" }).trim());
console.log(`Saved the home: ${24 * DEALS} pages, ${stations} stations.`);
process.exit(0);
