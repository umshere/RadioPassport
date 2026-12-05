/**
 * Registers the Elsewhere service worker so failed navigations show the calm
 * offline page instead of a browser error. Safe to call in any browser.
 */
export function registerServiceWorker(
  nav: Pick<Navigator, "serviceWorker"> | undefined = typeof navigator !== "undefined" ? navigator : undefined,
  win: Pick<Window, "addEventListener"> | undefined = typeof window !== "undefined" ? window : undefined,
  doc: Pick<Document, "readyState"> | undefined = typeof document !== "undefined" ? document : undefined
): void {
  if (!nav || !("serviceWorker" in nav) || !nav.serviceWorker) return;

  const register = () => {
    nav.serviceWorker.register("/sw.js", { scope: "/" }).catch(() => {
      // Private windows or restricted contexts may reject SW registration; ignore quietly.
    });
  };

  if (doc?.readyState === "complete" || !win) {
    register();
  } else {
    win.addEventListener("load", register, { once: true });
  }
}
