import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

const read = (p: string) => readFileSync(p, "utf8");

describe("IconButton", () => {
  it("is the one frame behind the header Search and Settings buttons", () => {
    expect(read("app/components/SiteBar.tsx")).toContain("<IconButton");
    expect(read("app/components/GlobalSearch.tsx")).toContain("<IconButton");
    expect(read("app/components/ui/IconButton.tsx")).toContain('"ew-iconbtn"');
  });
  it("owns its frame in one stylesheet, not per button", () => {
    const css = read("app/styles/09-button-states.css");
    expect(css).toMatch(/\.ew-iconbtn \{[^}]*border: 1px solid var\(--ew-foil-line\)/);
    expect(css).toMatch(/@media \(max-width: 699px\) \{\s*\.ew-iconbtn \{ width: 44px; height: 44px/);
    for (const f of ["app/styles/19-search.css", "app/styles/22-settings.css"]) {
      expect(read(f)).not.toMatch(/ew-site-search|ew-settings-trigger/);
    }
  });
});
