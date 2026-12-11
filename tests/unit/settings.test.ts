import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { SettingsSwitch } from "../../app/components/settings/SettingsSheet";
import { MOTION_STORAGE_KEY, readReducedMotion } from "../../app/state/motionStore";

describe("web settings model", () => {
  it("reads the saved reduced-motion setting without changing its storage value", () => {
    expect(MOTION_STORAGE_KEY).toBe("elsewhere-motion-reduced");
    expect(readReducedMotion("1")).toBe(true);
    expect(readReducedMotion("0")).toBe(false);
    expect(readReducedMotion(null)).toBe(false);
  });

  it("renders a labelled switch with its current value", () => {
    const markup = renderToStaticMarkup(createElement(SettingsSwitch, {
      label: "Quiet Keeper",
      checked: true,
      onChange: () => undefined,
    }));
    expect(markup).toContain('role="switch"');
    expect(markup).toContain('aria-label="Quiet Keeper"');
    expect(markup).toContain('aria-checked="true"');
  });
});
