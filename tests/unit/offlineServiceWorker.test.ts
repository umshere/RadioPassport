import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import vm from "node:vm";
import { describe, expect, it, vi } from "vitest";
import { registerServiceWorker } from "~/utils/registerServiceWorker";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");

function loadServiceWorker(fetchMock: typeof fetch) {
  const listeners = new Map<string, (event: unknown) => void>();
  const stored = new Map<string, Response>();
  const cacheObj = {
    addAll: vi.fn(async (urls: string[]) => {
      for (const u of urls) stored.set(u, new Response(`cached:${u}`, { status: 200 }));
    }),
  };
  const cachesMock = {
    open: vi.fn(async () => cacheObj),
    keys: vi.fn(async () => ["elsewhere-offline-v0", "elsewhere-offline-v1"]),
    delete: vi.fn(async () => true),
    match: vi.fn(async (url: string) => stored.get(url)),
  };
  const selfObj = {
    location: { origin: "https://elsewheremusic.com" },
    addEventListener: (type: string, fn: (event: unknown) => void) => {
      listeners.set(type, fn);
    },
    skipWaiting: vi.fn(async () => {}),
    clients: { claim: vi.fn(async () => {}) },
  };

  const sandbox = {
    self: selfObj,
    caches: cachesMock,
    fetch: fetchMock,
    URL,
    Response,
    Headers,
  };
  vm.runInNewContext(read("public/sw.js"), sandbox);
  return { listeners, cachesMock, cacheObj, selfObj };
}

describe("offline page and service worker", () => {
  it("precaches /offline.html on install and cleans old caches on activate", async () => {
    const { listeners, cacheObj, cachesMock, selfObj } = loadServiceWorker(vi.fn());

    let installPromise: Promise<unknown> | undefined;
    listeners.get("install")?.({
      waitUntil: (p: Promise<unknown>) => {
        installPromise = p;
      },
    });
    await installPromise;
    expect(cacheObj.addAll).toHaveBeenCalledWith(["/offline.html", "/elsewhere-favicon.svg"]);
    expect(selfObj.skipWaiting).toHaveBeenCalled();

    let activatePromise: Promise<unknown> | undefined;
    listeners.get("activate")?.({
      waitUntil: (p: Promise<unknown>) => {
        activatePromise = p;
      },
    });
    await activatePromise;
    expect(cachesMock.delete).toHaveBeenCalledWith("elsewhere-offline-v0");
    expect(cachesMock.delete).not.toHaveBeenCalledWith("elsewhere-offline-v1");
    expect(selfObj.clients.claim).toHaveBeenCalled();
  });

  it("never intercepts audio streams, range requests, API calls, or cross-origin fetches", () => {
    const { listeners } = loadServiceWorker(vi.fn());
    const onFetch = listeners.get("fetch")!;

    const cases = [
      { method: "GET", mode: "no-cors", destination: "audio", url: "https://stream.example.com/live.mp3", headers: new Headers() },
      { method: "GET", mode: "navigate", destination: "audio", url: "https://elsewheremusic.com/stream", headers: new Headers() },
      { method: "GET", mode: "navigate", destination: "document", url: "https://elsewheremusic.com/live.m3u8", headers: new Headers() },
      { method: "GET", mode: "navigate", destination: "document", url: "https://elsewheremusic.com/api/station", headers: new Headers() },
      { method: "GET", mode: "navigate", destination: "document", url: "https://other.example.com/", headers: new Headers() },
      { method: "GET", mode: "navigate", destination: "document", url: "https://elsewheremusic.com/", headers: new Headers({ range: "bytes=0-1023" }) },
      { method: "POST", mode: "navigate", destination: "document", url: "https://elsewheremusic.com/", headers: new Headers() },
      { method: "GET", mode: "cors", destination: "empty", url: "https://elsewheremusic.com/assets/app.js", headers: new Headers() },
    ];

    for (const request of cases) {
      const respondWith = vi.fn();
      onFetch({ request, respondWith });
      expect(respondWith).not.toHaveBeenCalled();
    }
  });

  it("serves the cached offline page when a same-origin navigation fails offline", async () => {
    const failingFetch = vi.fn(async () => {
      throw new TypeError("Failed to fetch");
    }) as unknown as typeof fetch;
    const { listeners } = loadServiceWorker(failingFetch);

    let installPromise: Promise<unknown> | undefined;
    listeners.get("install")?.({ waitUntil: (p: Promise<unknown>) => { installPromise = p; } });
    await installPromise;

    let responsePromise: Promise<Response> | undefined;
    listeners.get("fetch")?.({
      request: {
        method: "GET",
        mode: "navigate",
        destination: "document",
        url: "https://elsewheremusic.com/genre/jazz",
        headers: new Headers(),
      },
      respondWith: (p: Promise<Response>) => {
        responsePromise = p;
      },
    });

    const response = await responsePromise;
    expect(response?.status).toBe(200);
    expect(await response?.text()).toBe("cached:/offline.html");
  });

  it("ships a calm, self-contained offline page with a typed retry button", () => {
    const html = read("public/offline.html");
    expect(html).toContain("You’re offline.");
    expect(html).toContain('<button type="button" id="retry">Try again</button>');
    expect(html).not.toMatch(/<link[^>]+rel="stylesheet"/i);
    expect(html).not.toMatch(/<script[^>]+src=/i);
    expect(html).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);
  });

  it("registers /sw.js on client entry and serves it uncached in vercel.json", () => {
    expect(read("app/entry.client.tsx")).toContain("registerServiceWorker()");
    const vercel = read("vercel.json");
    expect(vercel).toContain('"/sw.js"');
    expect(vercel).toContain("max-age=0, must-revalidate");

    const register = vi.fn(async () => ({} as ServiceWorkerRegistration));
    registerServiceWorker(
      { serviceWorker: { register } as unknown as ServiceWorkerContainer },
      undefined,
      { readyState: "complete" }
    );
    expect(register).toHaveBeenCalledWith("/sw.js", { scope: "/" });

    expect(() => registerServiceWorker(undefined, undefined, undefined)).not.toThrow();
  });
});
