import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import {
  ANDROID_BANNER_DISMISS_DAYS,
  ANDROID_PACKAGE_ID,
  ANDROID_PLAY_URL,
  buildAndroidOpenHref,
  isAndroidBrowser,
  isAndroidChrome,
  isSupportedAndroidAppPath,
  shouldShowAndroidBanner,
} from "~/utils/androidApp";

const root = resolve(__dirname, "../..");
const read = (path: string) => readFileSync(resolve(root, path), "utf8");

describe("Android app smart links and banner policy (Astra 6.3 M10–M12)", () => {
  const androidChromeUa = "Mozilla/5.0 (Linux; Android 14; SM-S928U) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36";
  const androidFirefoxUa = "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0";
  const androidSamsungUa = "Mozilla/5.0 (Linux; Android 14; SM-S928U) AppleWebKit/537.36 SamsungBrowser/25.0 Chrome/121.0 Mobile Safari/537.36";
  const iphoneUa = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 Version/17.5 Mobile/15E148 Safari/604.1";
  const macUa = "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 Chrome/126.0 Safari/537.36";

  it("distinguishes Android Chrome from other Android browsers and desktop/iOS", () => {
    expect(isAndroidBrowser(androidChromeUa)).toBe(true);
    expect(isAndroidBrowser(androidFirefoxUa)).toBe(true);
    expect(isAndroidBrowser(iphoneUa)).toBe(false);
    expect(isAndroidBrowser(macUa)).toBe(false);

    expect(isAndroidChrome(androidChromeUa)).toBe(true);
    expect(isAndroidChrome(androidFirefoxUa)).toBe(false);
    expect(isAndroidChrome(androidSamsungUa)).toBe(false);
  });

  it("only builds in-app links for supported native routes (/t/, /artist/, /genre/) or current station ticket", () => {
    expect(isSupportedAndroidAppPath("/t/abc-123")).toBe(true);
    expect(isSupportedAndroidAppPath("/artist/queen")).toBe(true);
    expect(isSupportedAndroidAppPath("/genre/rock")).toBe(true);
    expect(isSupportedAndroidAppPath("/")).toBe(false);
    expect(isSupportedAndroidAppPath("/listen")).toBe(false);
    expect(isSupportedAndroidAppPath("/atlas")).toBe(false);
    expect(isSupportedAndroidAppPath("/passport")).toBe(false);
    expect(isSupportedAndroidAppPath("/r/room-1")).toBe(false);

    // Chrome + unsupported path with NO station → direct Play Store URL
    expect(buildAndroidOpenHref({ pathname: "/", search: "", userAgent: androidChromeUa })).toEqual({
      href: ANDROID_PLAY_URL,
      canOpenInApp: false,
    });

    // Chrome + unsupported path WITH playing station → intent:// to /t/<uuid>
    const withStation = buildAndroidOpenHref({
      pathname: "/listen",
      search: "",
      userAgent: androidChromeUa,
      stationUuid: "st-999",
    });
    expect(withStation.canOpenInApp).toBe(true);
    expect(withStation.href).toContain(`intent://elsewheremusic.com/t/st-999#Intent;scheme=https;package=${ANDROID_PACKAGE_ID};`);
    expect(withStation.href).toContain(encodeURIComponent(ANDROID_PLAY_URL));

    // Firefox Android + supported route → verified HTTPS App Link (no intent://)
    expect(buildAndroidOpenHref({ pathname: "/t/abc-123", search: "", userAgent: androidFirefoxUa })).toEqual({
      href: "https://elsewheremusic.com/t/abc-123",
      canOpenInApp: true,
    });

    // Desktop / iOS → direct Play Store URL
    expect(buildAndroidOpenHref({ pathname: "/t/abc-123", search: "", userAgent: iphoneUa })).toEqual({
      href: ANDROID_PLAY_URL,
      canOpenInApp: false,
    });
  });

  it("shows the top banner only on non-standalone Android mobile unless overridden or recently dismissed", () => {
    const now = 1_800_000_000_000;
    const dayMs = 86_400_000;

    expect(shouldShowAndroidBanner({ userAgent: androidChromeUa, search: "", standalone: false, dismissedAt: null, now })).toBe(true);
    expect(shouldShowAndroidBanner({ userAgent: iphoneUa, search: "", standalone: false, dismissedAt: null, now })).toBe(false);
    expect(shouldShowAndroidBanner({ userAgent: macUa, search: "", standalone: false, dismissedAt: null, now })).toBe(false);
    expect(shouldShowAndroidBanner({ userAgent: androidChromeUa, search: "", standalone: true, dismissedAt: null, now })).toBe(false);
    expect(shouldShowAndroidBanner({ userAgent: androidChromeUa, search: "", standalone: false, dismissedAt: now - 3 * dayMs, now })).toBe(false);
    expect(
      shouldShowAndroidBanner({
        userAgent: androidChromeUa,
        search: "",
        standalone: false,
        dismissedAt: now - (ANDROID_BANNER_DISMISS_DAYS + 1) * dayMs,
        now,
      }),
    ).toBe(true);
    expect(shouldShowAndroidBanner({ userAgent: macUa, search: "?androidBanner=1", standalone: false, dismissedAt: now, now })).toBe(true);
  });
});

describe("Android Play Store showcase wiring and guards", () => {
  it("keeps related_applications in public/manifest.json without blocking PWA installability (M12)", () => {
    const manifest = JSON.parse(read("public/manifest.json"));
    expect(manifest.prefer_related_applications).toBe(false);
    expect(manifest.related_applications[0]).toMatchObject({
      platform: "play",
      id: "com.elsewheremusic.app",
      url: ANDROID_PLAY_URL,
    });
  });

  it("wires the smart banner, Home showcase band, and upgraded Settings card with zero banned words", () => {
    const rootSrc = read("app/root.tsx");
    expect(rootSrc).toContain("<AndroidAppBanner />");

    const homeSrc = read("app/pages/HomeRedesign.tsx");
    expect(homeSrc).toContain("<HomeAndroidBand />");

    for (const file of [
      "app/components/AndroidAppBanner.tsx",
      "app/components/home/HomeAndroidBand.tsx",
      "app/components/settings/SettingsSheet.tsx",
    ]) {
      const src = read(file);
      expect(src, file).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
    }

    const bannerSrc = read("app/components/AndroidAppBanner.tsx");
    expect(bannerSrc).toContain('type="button"');
    expect(read("app/components/settings/SettingsSheet.tsx")).toContain("ew-settings-android-card");
  });

  it("keeps new Android showcase CSS token-colored with zero box-shadow or hardcoded hex", () => {
    const shell = read("app/styles/02-shell-intro.css");
    const home = read("app/styles/14-home.css");
    const settings = read("app/styles/22-settings.css");

    for (const [label, css, marker] of [
      ["02-shell-intro.css", shell, "/* Slim Android-only smart top banner"],
      ["14-home.css", home, "/* Dedicated Google Play showcase band"],
      ["22-settings.css", settings, "/* Framed Android Google Play promo card"],
    ] as const) {
      const start = css.indexOf(marker);
      expect(start, label).toBeGreaterThan(-1);
      const section = css.slice(start);
      expect(section, label).not.toMatch(/box-shadow/);
      expect(section, label).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    }
  });
});
