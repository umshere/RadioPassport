import { afterEach, describe, expect, it, vi } from "vitest";
import { PILOT_STEPS, pilotField, pilotReport } from "~/utils/pilot";
import { WEB_INSTRUMENTED_STEPS } from "~/utils/pilotMeasure";

/* features/04-evidence.feature @K10, server scenarios. */

vi.mock("~/services/admin/counters.server", () => ({ bump: vi.fn(), bumpCountry: vi.fn(), bumpPilot: vi.fn(), bumpReferrer: vi.fn() }));
const counters = await import("~/services/admin/counters.server");
const { action } = await import("~/routes/api.usage");

const good = { event: "pilot", platform: "web", variant: "treatment", step: "tune" };
async function post(body: unknown, headers: Record<string, string> = {}) {
  const request = new Request("http://localhost/api/usage", { method: "POST", headers, body: JSON.stringify(body) });
  return (await action({ request, params: {}, context: {} })).status;
}

afterEach(() => {
  vi.unstubAllEnvs();
  vi.clearAllMocks();
});

describe("Separate variants without changing existing reporting", () => {
  it("counts an allowed pilot event once, and no original counter", async () => {
    vi.stubEnv("KEEPER_JOURNEY_ENABLED", "true");
    const log = vi.spyOn(console, "log").mockImplementation(() => {});
    expect(await post(good)).toBe(204);
    expect(vi.mocked(counters.bumpPilot).mock.calls).toEqual([["pilot:web:treatment:tune"]]);
    expect(counters.bump).not.toHaveBeenCalled();
    log.mockRestore();
  });
  it("rejects invalid dimensions and free text without storing or logging them", async () => {
    vi.stubEnv("KEEPER_JOURNEY_ENABLED", "true");
    const log = vi.spyOn(console, "log").mockImplementation(() => {});
    for (const bad of [
      { ...good, platform: "ios" },
      { ...good, variant: "b" },
      { ...good, step: "station" },
      { ...good, station: "ew-curated-radio-mango" },
      { ...good, text: "where am I" },
      { event: "pilot" },
    ]) {
      expect(pilotField(bad)).toBeNull();
      await post(bad);
    }
    expect(counters.bumpPilot).not.toHaveBeenCalled();
    expect(counters.bump).not.toHaveBeenCalled();
    expect(log).not.toHaveBeenCalled();
    log.mockRestore();
  });
  it("stores nothing under Do Not Track or with the pilot off", async () => {
    await post(good);
    vi.stubEnv("KEEPER_JOURNEY_ENABLED", "true");
    await post(good, { dnt: "1" });
    expect(counters.bumpPilot).not.toHaveBeenCalled();
  });
  it("leaves the original counters working", async () => {
    const log = vi.spyOn(console, "log").mockImplementation(() => {});
    await post({ event: "desk_rec_tune" });
    expect(counters.bump).toHaveBeenCalledOnce();
    log.mockRestore();
  });
  it("compares sustained listens per eligible visit within a platform; unknown stays unknown", () => {
    const counts = Object.fromEntries(PILOT_STEPS.map((s) => [`pilot:web:treatment:${s}`, 0]));
    Object.assign(counts, {
      "pilot:web:treatment:eligible": 10,
      "pilot:web:treatment:tune": 4,
      "pilot:web:treatment:audio_started": 3,
      "pilot:web:treatment:listened_30s": 2,
      "pilot:android:treatment:eligible": 5,
    });
    const rows = pilotReport([{ counts }], { web: WEB_INSTRUMENTED_STEPS });
    const web = rows.find((r) => r.platform === "web" && r.variant === "treatment")!;
    const droid = rows.find((r) => r.platform === "android" && r.variant === "treatment")!;
    expect(web.rates).toEqual({ listened: 0.2, started: 0.75, failed: 0, returned: null });
    expect(droid.rates.listened).toBeNull();
    expect(droid.rates.started).toBeNull();
    // Audio starts without an installed 30-second watcher are not 0% listening.
    const partial = pilotReport([{ counts }], { web: ["eligible", "tune", "audio_started"] });
    const half = partial.find((r) => r.platform === "web" && r.variant === "treatment")!;
    expect(half.rates).toEqual({ listened: null, started: 0.75, failed: null, returned: null });
  });
});
