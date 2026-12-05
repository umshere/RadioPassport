import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import {
  buildMiniPlayerStyles,
  canOpenMiniPlayer,
  miniPlayerSubtitle,
  miniPlayerTitle,
} from "~/utils/miniPlayer";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");

describe("floating mini player (Document Picture-in-Picture)", () => {
  it("hides where Document PiP is unavailable or on coarse-pointer phones", () => {
    expect(canOpenMiniPlayer(undefined)).toBe(false);
    expect(canOpenMiniPlayer(null)).toBe(false);
    expect(canOpenMiniPlayer({})).toBe(false);
    expect(
      canOpenMiniPlayer({
        documentPictureInPicture: { requestWindow: async () => ({} as Window) },
        matchMedia: () => ({ matches: true } as MediaQueryList),
      })
    ).toBe(false);
  });

  it("enables on desktop browsers exposing documentPictureInPicture.requestWindow", () => {
    expect(
      canOpenMiniPlayer({
        documentPictureInPicture: { requestWindow: async () => ({} as Window) },
        matchMedia: () => ({ matches: false } as MediaQueryList),
      })
    ).toBe(true);
  });

  it("shows the live song only when the station sends one, never inventing a title", () => {
    expect(miniPlayerSubtitle("Miles Davis — Blue in Green", "Tokyo, Japan")).toEqual({
      text: "Miles Davis — Blue in Green",
      isTrack: true,
    });
    expect(miniPlayerSubtitle(null, "Tokyo, Japan")).toEqual({
      text: "Tokyo, Japan",
      isTrack: false,
    });
    expect(miniPlayerSubtitle("   ", "")).toBeNull();
  });

  it("formats the floating window title cleanly", () => {
    expect(miniPlayerTitle("FIP")).toBe("FIP · Elsewhere");
    expect(miniPlayerTitle("")).toBe("Elsewhere");
    expect(miniPlayerTitle(null)).toBe("Elsewhere");
  });

  it("styles the PiP window with tokens and no hard-coded hex colours", () => {
    const css = buildMiniPlayerStyles({ "--ew-ink": "rgb(14 11 9)" });
    expect(css).toContain("--ew-ink: rgb(14 11 9)");
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(css).not.toMatch(/box-shadow/);
  });

  it("mounts MiniPlayerButton in the dock with typed buttons and clean lifecycle", () => {
    const dock = read("app/components/PlayerDock.tsx");
    expect(dock).toContain("<MiniPlayerButton />");

    const component = read("app/components/MiniPlayerButton.tsx");
    const buttons = component.match(/<button\b[^>]*/g) ?? [];
    expect(buttons.length).toBeGreaterThan(0);
    for (const button of buttons) expect(button).toContain('type="button"');
    expect(component).toContain("documentPictureInPicture");
    expect(component).toContain("pagehide");
    expect(component).not.toMatch(/\.stop\(/);

    const css = readAppCss();
    expect(css).toMatch(/\.rp-dock-pip \{[^}]*width: 44px; height: 44px/);
  });
});
