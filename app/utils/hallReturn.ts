export type HallReturnContext = {
  /** The page the listener left for the Desk ("/", "/atlas" or "/passport"). */
  pathname?: string;
  search: string;
  country: string | null;
  language: string | null;
  scrollTop: number;
  /** The Book Spread's two pages, each with its own scroll. */
  leftScrollTop?: number;
  rightScrollTop?: number;
  overlayScrollTop: number;
};


export function captureHallReturnContext(): HallReturnContext {
  if (typeof window === "undefined") {
    return { search: "", country: null, language: null, scrollTop: 0, overlayScrollTop: 0 };
  }
  const page = document.querySelector<HTMLElement>(".ew-home");
  // A country sheet carries the country itself; on a Book Spread the right
  // page does, and that page is what scrolls.
  const overlay =
    document.querySelector<HTMLElement>("[data-hall-country]") ??
    document.querySelector<HTMLElement>(".rp-overlay");
  const left = document.querySelector<HTMLElement>(".ew-home-landing");
  const right = document.querySelector<HTMLElement>(".ew-home-main");
  const context: HallReturnContext = {
    pathname: window.location.pathname,
    search: window.location.search,
    country: overlay?.dataset.hallCountry ?? null,
    language: overlay?.dataset.hallLanguage ?? null,
    scrollTop: page?.scrollTop ?? window.scrollY,
    leftScrollTop: left?.scrollTop ?? 0,
    rightScrollTop: right?.scrollTop ?? 0,
    overlayScrollTop: overlay?.scrollTop ?? 0,
  };
  const historyState = window.history.state as { usr?: Record<string, unknown> } | null;
  window.history.replaceState(
    { ...(historyState ?? {}), usr: { ...(historyState?.usr ?? {}), hallReturn: context } },
    "",
    `${window.location.pathname}${window.location.search}${window.location.hash}`,
  );
  return context;
}

export function hallReturnToDesk() {
  return { to: "/listen", state: { hallReturn: captureHallReturnContext() } };
}

export function hallReturnFromState(state: unknown): HallReturnContext | null {
  if (!state || typeof state !== "object") return null;
  const value = state as { hallReturn?: HallReturnContext; usr?: { hallReturn?: HallReturnContext } };
  const context = value.hallReturn ?? value.usr?.hallReturn;
  return context && typeof context.search === "string" ? context : null;
}

export function hallReturnLink(state: unknown) {
  const context = hallReturnFromState(state);
  if (!context) return "/";
  const pathname = context.pathname === "/atlas" || context.pathname === "/passport" ? context.pathname : "/";
  return { pathname, search: context.search };
}

export function hallReturnLabel(state: unknown) {
  const context = hallReturnFromState(state);
  const place = context?.language || context?.country;
  if (place) return `Back to ${place} stations`;
  if (context?.pathname === "/passport") return "Back to your Passport";
  return context?.pathname === "/atlas" ? "Back to the Atlas" : "Back to the Hall";
}

/**
 * The small back arrow in the site bar, on every page but Home. The desk goes
 * back to the hall it came from (with that hall's search). Any other page
 * steps back one page when it was reached inside Elsewhere, and goes Home
 * when it was opened straight from a link (Remix gives that first entry the
 * key "default").
 */
export type SiteBack = "none" | "hall" | "history" | "home";

export function siteBackFor(pathname: string, locationKey: string | null | undefined): SiteBack {
  if (pathname === "/" || pathname === "") return "none";
  if (pathname === "/listen") return "hall";
  return locationKey && locationKey !== "default" ? "history" : "home";
}
