import { describe, expect, it } from "vitest";
import { strollDistance, strollMs, welcomeDue, WELCOME_GAP_MS } from "~/components/keeper/keeperWelcome";
import { VOICE } from "~/components/keeper/keeperVoice";

describe("the Keeper's hello", () => {
  const now = 1_800_000_000_000;

  it("greets a first landing, keeps quiet on a quick return, and welcomes back after a gap", () => {
    expect(welcomeDue(null, now)).toBe("first");
    expect(welcomeDue("nonsense", now)).toBe("first");
    expect(welcomeDue(String(now - 60_000), now)).toBeNull();
    expect(welcomeDue(String(now - WELCOME_GAP_MS), now)).toBe("back");
  });

  it("names Elsewhere in every version", () => {
    for (const kind of ["first", "back"] as const) {
      expect(VOICE.skyHello(kind)).toMatch(/^Hi, welcome.*Elsewhere/);
      expect(VOICE.guideHello(kind)).toMatch(/^Hi, welcome.*Elsewhere/);
    }
  });

  it("walks only where there is room, and never off his ground", () => {
    expect(strollDistance(0, 0)).toBe(0);
    expect(strollDistance(150, 104)).toBe(0);
    expect(strollDistance(350, 104)).toBe(246);
    expect(strollDistance(2000, 160)).toBe(420);
    expect(strollMs(420)).toBeGreaterThan(strollMs(60));
  });
});
