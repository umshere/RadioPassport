import { createElement, createRef } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { KeeperRadialMenu } from "~/components/keeper/KeeperRadialMenu";
import { SettingsSwitch } from "~/components/settings/SettingsSheet";
import { CopyMomentButton } from "~/components/ui/CopyMomentButton";
import { LikeBurstGlyph } from "~/components/ui/LikeBurstGlyph";
import { LiveLevelBars } from "~/components/ui/LiveLevelBars";
import { handoffDelayMs, PaperPlaneGlyph, PLANE_FLIGHT_MS, PLANE_HANDOFF_MS } from "~/components/ui/PaperPlaneGlyph";
import { SignalTableIcon } from "~/components/share/RoomIcons";
import { evaluateSwipeDismiss } from "~/hooks/useSwipeDismiss";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import { readAppCss } from "./appCss";

const root = resolve(__dirname, "../..");

function makeStation(uuid: string): Station {
  return {
    uuid,
    name: `Station ${uuid}`,
    url: `https://example.com/${uuid}.mp3`,
    streamUrl: `https://example.com/${uuid}.mp3`,
    favicon: "",
    country: "Japan",
    countryCode: "JP",
    state: null,
    language: "japanese",
    tags: "ambient",
    bitrate: 128,
    codec: "mp3",
  };
}

describe("Elsewhere web UI moments CSS", () => {
  const css = readAppCss();

  it("defines the shared spring token with linear() progressive enhancement", () => {
    expect(css).toContain("--ew-spring: cubic-bezier(.34, 1.48, .64, 1);");
    expect(css).toContain("@supports (transition-timing-function: linear(0, 1))");
    expect(css).toContain("linear(0, 0.009");
  });

  it("includes all seven UI moments and reduced-motion guards", () => {
    // 1. Copy button
    expect(css).toContain(".ew-copy-btn");
    expect(css).toContain(".ew-copy-reel");
    expect(css).toContain(".ew-copy-check");
    // 2. Like burst
    expect(css).toContain(".ew-like-wrap");
    expect(css).toContain("ew-like-pop");
    expect(css).toContain("ew-like-ring");
    // 3. Signal return & level bars
    expect(css).toContain(".ew-signal-return");
    expect(css).toContain("ew-signal-sweep");
    expect(css).toContain(".ew-level-bars");
    expect(css).toContain("ew-level-dance");
    // 4. Flip coin
    expect(css).toContain(".ew-theme-coin");
    expect(css).toContain("rotateY(180deg)");
    // 5. Gliding hour rail & anchor-positioned red-to-gold tabs across the app
    expect(css).toContain("--ew-glide-border:");
    expect(css).toContain("--ew-glide-fill:");
    expect(css).toContain(".ew-gates .ew-hours::before");
    expect(css).toContain("top: 4px;");
    expect(css).toContain("bottom: 4px;");
    expect(css).toContain("outline-offset: -1.5px;");
    expect(css).toContain(".ew-aurora-scene");
    expect(css).toContain("transition: opacity 2.4s");
    for (const anchorName of [
      "--ew-genre-active",
      "--ew-anchor-settings-theme",
      "--ew-anchor-settings-sleep",
      "--ew-anchor-ticket-shape",
      "--ew-anchor-yours",
      "--ew-anchor-dock-sleep",
      "--ew-anchor-atlas-region",
      "--ew-anchor-lang",
      "--ew-anchor-nav-rail",
    ]) {
      expect(css, anchorName).toContain(`anchor-name: ${anchorName}`);
    }
    // Bright hour-signal gradient tokens
    expect(css).toContain("--ew-signal-dawn-a:");
    expect(css).toContain("--ew-signal-midday-a:");
    expect(css).toContain("--ew-signal-dusk-a:");
    expect(css).toContain("--ew-signal-night-a:");
    const dockSource = readFileSync(resolve(root, "app/components/PlayerDock.tsx"), "utf8");
    expect(dockSource).toContain("data-hour={dockHour ?? undefined}");
    expect(dockSource).toContain("solarHourFromLocal(stationDate)");
    expect(dockSource).toContain("ew-signal-grad");
    // 6. Paper plane send
    expect(css).toContain(".ew-plane-svg");
    expect(css).toContain("ew-plane-launch");
    // 7. Breath orb
    expect(css).toContain(".ew-signal-breath");
    expect(css).toContain(".ew-dock-breath");
    expect(css).toContain("4s ease-in-out infinite");
    // 8. Settings rocker switch & Keeper radial menu
    expect(css).toContain(".ew-settings-switch-thumb");
    expect(css).toContain(".ew-radial");
    expect(css).toContain(".ew-radial-item");
    expect(css).toContain(".ew-keeper-hush-badge");
    // 9. Swipe-to-dismiss & close buttons on floating cards
    expect(css).toContain(".ew-swipe-card");
    expect(css).toContain(".rp-toast-close");
    expect(css).toContain(".ew-tune-close");
    expect(css).toContain(".ew-trail-whisper-close");
  });

  it("keeps new moment styles token-coloured with zero box-shadow or hardcoded hex in owned sheets", () => {
    for (const file of [
      "app/styles/10-keeper.css",
      "app/styles/11-desk.css",
      "app/styles/12-share.css",
      "app/styles/14-home.css",
      "app/styles/17-genre.css",
      "app/styles/22-settings.css",
    ]) {
      const sheet = readFileSync(resolve(root, file), "utf8");
      expect(sheet, file).not.toMatch(/box-shadow/);
      expect(sheet, file).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    }
  });

  it("keeps banned words out of the new UI moment files", () => {
    for (const file of [
      "app/hooks/useBurstTrigger.ts",
      "app/components/ui/CopyMomentButton.tsx",
      "app/components/ui/LiveLevelBars.tsx",
      "app/components/ui/LikeBurstGlyph.tsx",
      "app/components/ui/PaperPlaneGlyph.tsx",
      "app/components/settings/SettingsIcons.tsx",
      "app/components/keeper/KeeperRadialMenu.tsx",
      "app/hooks/useSwipeDismiss.ts",
    ]) {
      const src = readFileSync(resolve(root, file), "utf8");
      expect(src, file).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
    }
  });
});

describe("Elsewhere web UI moment components", () => {
  it("renders CopyMomentButton with type=button, never disabled, and data-copied state", () => {
    const idle = renderToStaticMarkup(
      createElement(CopyMomentButton, { copied: false, label: "Copy link" }),
    );
    expect(idle).toContain('type="button"');
    expect(idle).not.toContain("disabled");
    expect(idle).not.toContain('data-copied="true"');
    expect(idle).toContain("Copy link");

    const done = renderToStaticMarkup(
      createElement(CopyMomentButton, { copied: true, label: "Copy link", copiedLabel: "Copied" }),
    );
    expect(done).toContain('data-copied="true"');
    expect(done).toContain("Copied");
    expect(done).not.toContain("disabled");
  });

  it("renders LikeBurstGlyph burst state and LiveLevelBars with four decorative bars", () => {
    const heart = renderToStaticMarkup(
      createElement(LikeBurstGlyph, { on: true, bursting: true }),
    );
    expect(heart).toContain('data-on="true"');
    expect(heart).toContain('data-burst="true"');
    expect(heart).toContain("ew-like-burst-ring");

    const bars = renderToStaticMarkup(createElement(LiveLevelBars));
    expect(bars).toContain('aria-hidden="true"');
    expect(bars.match(/<i><\/i>/g)).toHaveLength(4);
  });

  it("adds the breath ring to SignalTableIcon only when live", () => {
    const idle = renderToStaticMarkup(createElement(SignalTableIcon, { live: false }));
    expect(idle).not.toContain("ew-signal-breath");
    const live = renderToStaticMarkup(createElement(SignalTableIcon, { live: true }));
    expect(live).toContain("ew-signal-breath");
  });

  it("keeps the 3D flip coin and paper plane send wired consistently", () => {
    const plane = renderToStaticMarkup(createElement(PaperPlaneGlyph, { size: 16 }));
    expect(plane).toContain("ew-plane-stage");
    expect(plane).toContain("ew-plane-svg");
    const settings = readFileSync(resolve(root, "app/components/settings/SettingsSheet.tsx"), "utf8");
    expect(settings).toContain("ew-theme-coin");
    expect(settings).toContain("data-face={atmosphere}");
    expect(settings).toContain('setAtmosphere(atmosphere === "day" ? "night" : "day")');
    for (const file of [
      "app/components/settings/SettingsSheet.tsx",
      "app/components/SiteBar.tsx",
      "app/components/share/TicketSheet.tsx",
      "app/components/share/ShareButton.tsx",
      "app/components/PlayerDock.tsx",
      "app/components/keeper/KeeperCounter.tsx",
    ]) {
      expect(readFileSync(resolve(root, file), "utf8"), file).toContain("PaperPlaneGlyph");
    }
    for (const glyph of [
      "SettingsDialGlyph",
      "KeeperQuietGlyph",
      "MotionGlyph",
      "SleepClockGlyph",
      "ManualBookGlyph",
      "TicketStubGlyph",
      "CompassRouteGlyph",
      "AndroidPhoneGlyph",
    ]) {
      expect(settings, glyph).toContain(glyph);
    }
  });

  it("renders SettingsSwitch thumb markup and KeeperRadialMenu Quiet / Speak up states", () => {
    const sw = renderToStaticMarkup(
      createElement(SettingsSwitch, { label: "Quiet Keeper", checked: true, onChange: () => undefined }),
    );
    expect(sw).toContain("ew-settings-switch-thumb");
    expect(sw).toContain("ew-settings-switch-track");

    const triggerRef = createRef<HTMLElement>();
    const activeMenu = renderToStaticMarkup(
      createElement(KeeperRadialMenu, {
        open: true,
        direction: "right",
        hushed: false,
        canAsk: true,
        canTicket: true,
        canDesk: true,
        canPoke: true,
        onToggleHush: () => undefined,
        onAsk: () => undefined,
        onTicket: () => undefined,
        onDesk: () => undefined,
        onPoke: () => undefined,
        onClose: () => undefined,
        triggerRef,
      }),
    );
    expect(activeMenu).toContain('role="menu"');
    expect(activeMenu).toContain('role="menuitem"');
    expect(activeMenu).toContain('type="button"');
    expect(activeMenu).toContain('data-open="true"');
    expect(activeMenu).toContain("Quiet");
    expect(activeMenu).toContain("Ask");
    expect(activeMenu).toContain("Ticket");
    expect(activeMenu).toContain("Desk");

    const hushedMenu = renderToStaticMarkup(
      createElement(KeeperRadialMenu, {
        open: true,
        direction: "float-right",
        hushed: true,
        canAsk: true,
        canTicket: false,
        canDesk: false,
        canPoke: false,
        onToggleHush: () => undefined,
        onAsk: () => undefined,
        onTicket: () => undefined,
        onDesk: () => undefined,
        onPoke: () => undefined,
        onClose: () => undefined,
        triggerRef,
      }),
    );
    expect(hushedMenu).toContain("Speak up");
    expect(hushedMenu).toContain('data-active="true"');
    expect(hushedMenu).toContain('data-direction="float-right"');
  });

  it("evaluates swipe-to-dismiss distance and flick thresholds cleanly", () => {
    expect(evaluateSwipeDismiss(5, 120, 280)).toEqual({ dismiss: false, direction: 1 });
    expect(evaluateSwipeDismiss(32, 500, 280)).toEqual({ dismiss: false, direction: 1 });
    expect(evaluateSwipeDismiss(80, 400, 280)).toEqual({ dismiss: true, direction: 1 });
    expect(evaluateSwipeDismiss(-80, 400, 280)).toEqual({ dismiss: true, direction: -1 });
    expect(evaluateSwipeDismiss(32, 50, 280)).toEqual({ dismiss: true, direction: 1 });
    expect(evaluateSwipeDismiss(-30, 40, 280)).toEqual({ dismiss: true, direction: -1 });

    for (const file of [
      "app/components/radio-passport/ToastChannel.tsx",
      "app/components/keeper/KeeperRoam.tsx",
      "app/components/keeper/KeeperFloat.tsx",
      "app/components/share/TuneBridge.tsx",
      "app/components/share/ListenRoomBar.tsx",
      "app/components/radio-passport/TrailWhisper.tsx",
    ]) {
      const src = readFileSync(resolve(root, file), "utf8");
      expect(src, file).toContain("useSwipeDismiss");
      expect(src, file).toContain("ew-swipe-card");
    }
    expect(readFileSync(resolve(root, "app/components/radio-passport/ToastChannel.tsx"), "utf8")).toContain("rp-toast-close");
    expect(readFileSync(resolve(root, "app/components/share/TuneBridge.tsx"), "utf8")).toContain("ew-tune-close");
    expect(readFileSync(resolve(root, "app/components/share/ListenRoomBar.tsx"), "utf8")).toContain("ew-tune-close");
    expect(readFileSync(resolve(root, "app/components/radio-passport/TrailWhisper.tsx"), "utf8")).toContain("ew-trail-whisper-close");
  });

  it("keeps Ticket Sheet shape tabs and secondary actions consistent with icons and 360px layout", () => {
    const ticket = readFileSync(resolve(root, "app/components/share/TicketSheet.tsx"), "utf8");
    for (const icon of ["CardFrameIcon", "StoryFrameIcon", "QrStampIcon", "SignalTableIcon", "LinkChainIcon", "SaveDownloadIcon"]) {
      expect(ticket, icon).toContain(icon);
    }
    expect(ticket).toContain('copiedLabel="Saved"');
    const shareCss = readFileSync(resolve(root, "app/styles/12-share.css"), "utf8");
    expect(shareCss).toContain("flex-wrap: nowrap;");
    expect(shareCss).toContain(".ew-ticket-row .ew-ticket-act");
  });

  it("lets paper-plane takeoff animations run before in-app sheets open, collapsing to 0ms on reduced motion", () => {
    expect(PLANE_FLIGHT_MS).toBe(560);
    expect(PLANE_HANDOFF_MS).toBe(360);
    expect(handoffDelayMs(360, false)).toBe(360);
    expect(handoffDelayMs(360, true)).toBe(0);
    expect(handoffDelayMs(-10, false)).toBe(0);
    for (const file of [
      "app/components/SiteBar.tsx",
      "app/components/share/ShareButton.tsx",
      "app/components/PlayerDock.tsx",
      "app/components/settings/SettingsSheet.tsx",
      "app/components/keeper/KeeperRadialMenu.tsx",
    ]) {
      expect(readFileSync(resolve(root, file), "utf8"), file).toContain("launchThen");
    }
  });

  it("wires KeeperRadialMenu with sky-left direction into HomeSky", () => {
    const sky = readFileSync(resolve(root, "app/components/home/HomeSky.tsx"), "utf8");
    expect(sky).toContain("KeeperRadialMenu");
    expect(sky).toContain('direction="sky-left"');
    expect(sky).toContain("ew-keeper-hush-badge");

    const triggerRef = createRef<HTMLElement>();
    const skyMenu = renderToStaticMarkup(
      createElement(KeeperRadialMenu, {
        open: true,
        direction: "sky-left",
        hushed: false,
        canAsk: true,
        canTicket: true,
        canDesk: true,
        canPoke: false,
        onToggleHush: () => undefined,
        onAsk: () => undefined,
        onTicket: () => undefined,
        onDesk: () => undefined,
        onPoke: () => undefined,
        onClose: () => undefined,
        triggerRef,
      }),
    );
    expect(skyMenu).toContain('data-direction="sky-left"');
    expect(skyMenu).toContain("Quiet");
    expect(skyMenu).toContain("Desk");
  });
});

describe("playerStore buffering lifecycle", () => {
  it("tracks buffering on station start and clears on stop or setNowPlaying(null)", () => {
    const store = usePlayerStore.getState();
    store.stop();
    expect(usePlayerStore.getState().isBuffering).toBe(false);

    store.startStation(makeStation("ui-moments-a"), { autoPlay: true });
    expect(usePlayerStore.getState().isBuffering).toBe(true);

    store.setIsBuffering(false);
    expect(usePlayerStore.getState().isBuffering).toBe(false);

    store.setIsBuffering(true);
    expect(usePlayerStore.getState().isBuffering).toBe(true);

    store.setNowPlaying(null);
    expect(usePlayerStore.getState().isBuffering).toBe(false);

    store.startStation(makeStation("ui-moments-b"), { autoPlay: true });
    expect(usePlayerStore.getState().isBuffering).toBe(true);
    store.stop();
    expect(usePlayerStore.getState().isBuffering).toBe(false);
  });
});
